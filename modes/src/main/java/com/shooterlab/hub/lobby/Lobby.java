package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.match.MapReset;
import com.shooterlab.hub.match.MatchEnv;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Lobby and match engine (server side). One lobby per world. Modes: TDM, FFA, HARDPOINT.
 * Server owns every timer and score; players only see action bar text and titles, so everyone is in sync.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class Lobby {
    public enum Mode {
        TDM(true), FFA(false), HARDPOINT(true);
        final boolean teams;

        Mode(boolean teams) {
            this.teams = teams;
        }

        static Mode parse(String s) {
            for (Mode m : values()) if (m.name().equalsIgnoreCase(s)) return m;
            return null;
        }
    }

    public enum Phase { OFF, WAITING, COUNTDOWN, LIVE, ENDED }

    private static final class P {
        UUID id;
        String name;
        int team = -1;
        int kills, deaths;
        boolean dead;
        long respawnAt, protectUntil;
        double fx, fy, fz;
        boolean botTeam;
    }

    private static final Random RNG = new Random();
    private static final Map<UUID, P> players = new LinkedHashMap<>();
    private static final int[] score = new int[2];
    private static Phase phase = Phase.OFF;
    private static Mode mode = Mode.TDM;
    private static LobbyConfig.ModeRules rules = new LobbyConfig.ModeRules(12, 2, 75, 600, 3, 0);
    private static MapRules map;
    private static List<MapRules.Hill> hills = new ArrayList<>();
    private static long now;
    private static int countdown, warmupLeft, timeLeft, endLeft, hillIdx, hillLeft;
    private static boolean warnedNoSpawns;
    private static int botsPerTeam;

    public static void setBots(int n) {
        botsPerTeam = Math.max(0, Math.min(10, n));
    }

    public static int bots() {
        return botsPerTeam;
    }

    private Lobby() {}

    // ---------------------------------------------------------------- control

    private static void refresh(MinecraftServer s) {
        map = MapRules.forServer(s);
        LobbyConfig cfg = LobbyConfig.get();
        LobbyConfig.ModeRules r = cfg.modes.getOrDefault(mode.name(), new LobbyConfig.ModeRules(12, 2, 75, 600, 3, 60)).copy();
        LobbyConfig.ModeRules o = map.rules.get(mode.name());
        if (o != null) r.overlay(o);
        if (r.maxPlayers < 1) r.maxPlayers = 12;
        if (r.minPlayers < 1) r.minPlayers = 1;
        if (r.timeLimit < 30) r.timeLimit = 30;
        if (r.scoreLimit < 1) r.scoreLimit = 50;
        if (r.hillSeconds < 10) r.hillSeconds = 60;
        rules = r;
    }

    public static String enable(MinecraftServer s) {
        if (phase != Phase.OFF) return "Lobby is already on (" + phase + ").";
        phase = Phase.WAITING;
        refresh(s);
        if (LobbyConfig.get().autoJoin) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) join(p);
        }
        return "Lobby on. Mode " + mode + ", map " + map.name + ". Players join with /match join (or the MATCH button in the pause menu).";
    }

    public static String disable(MinecraftServer s) {
        if (phase == Phase.OFF) return "Lobby is already off.";
        boolean wasLive = phase == Phase.LIVE;
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) normal(sp);
        }
        players.clear();
        phase = Phase.OFF;
        CodCompat.matchEnd();
        MatchEnv.end(s, "lobby");
        BotBridge.stop(s);
        if (wasLive) resetMap(s);
        return "Lobby off.";
    }

    public static String setMode(MinecraftServer s, String name) {
        Mode m = Mode.parse(name);
        if (m == null) return "Unknown mode. Use tdm, ffa or hardpoint.";
        if (phase == Phase.LIVE) return "A match is running. Use /match stop first.";
        if (map == null) map = MapRules.forServer(s);
        if (!map.allows(m.name())) return "This map does not allow " + m + " (see /match map modes).";
        mode = m;
        refresh(s);
        return "Mode set to " + mode + ".";
    }

    public static String forceStart(MinecraftServer s) {
        if (phase == Phase.OFF) return "Lobby is off. Use /match on first.";
        if (phase == Phase.LIVE) return "A match is already running.";
        if (players.isEmpty()) return "Nobody is in the lobby. Use /match join.";
        begin(s);
        return "Match started.";
    }

    public static String stop(MinecraftServer s) {
        if (phase != Phase.LIVE) return "No match is running.";
        end(s, "stopped by an operator");
        return "Match stopped.";
    }

    public static String join(ServerPlayer p) {
        if (phase == Phase.OFF) return "The lobby is off. An operator can start it with /match on.";
        if (players.containsKey(p.getUUID())) return "You are already in the lobby.";
        if (players.size() >= rules.maxPlayers) return "Lobby full (" + players.size() + "/" + rules.maxPlayers + ").";
        P x = new P();
        x.id = p.getUUID();
        x.name = p.getGameProfile().getName();
        players.put(x.id, x);
        MinecraftServer s = p.getServer();
        if (phase == Phase.LIVE && s != null) {
            x.team = mode.teams ? smallerTeam() : -1;
            respawn(s, x);
        } else {
            toLobby(p);
        }
        return "Joined the lobby (" + players.size() + "/" + rules.maxPlayers + "). Mode " + mode + ".";
    }

    public static String leave(ServerPlayer p) {
        P x = players.remove(p.getUUID());
        if (x == null) return "You are not in the lobby.";
        normal(p);
        MinecraftServer s = p.getServer();
        if (s != null) afterLeave(s);
        return "Left the lobby.";
    }

    private static void afterLeave(MinecraftServer s) {
        if (phase != Phase.LIVE) return;
        if (players.isEmpty()) {
            resetMap(s);
            CodCompat.matchEnd();
            MatchEnv.end(s, "lobby");
            BotBridge.stop(s);
            phase = Phase.WAITING;
            return;
        }
        if (mode.teams && (teamCount(0) == 0 || teamCount(1) == 0)) end(s, "not enough players");
    }

    public static String status() {
        if (phase == Phase.OFF) return "Lobby off.";
        StringBuilder b = new StringBuilder();
        b.append(phase).append(" | ").append(mode).append(" | map ").append(map == null ? "?" : map.name)
                .append(" | players ").append(players.size()).append("/").append(rules.maxPlayers);
        if (mode.teams) b.append(" | RED ").append(score[0]).append(" BLUE ").append(score[1]);
        if (phase == Phase.LIVE) b.append(" | time ").append(fmt(timeLeft));
        for (P p : players.values()) {
            b.append("\n ").append(mode.teams ? (p.team == 0 ? "[R] " : "[B] ") : "").append(p.name)
                    .append("  K ").append(p.kills).append("  D ").append(p.deaths);
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- match flow

    private static void begin(MinecraftServer s) {
        refresh(s);
        warnedNoSpawns = false;
        hills = new ArrayList<>(map.hills);
        if (mode == Mode.HARDPOINT && hills.isEmpty()) {
            BlockPos sp = s.overworld().getSharedSpawnPos();
            MapRules.Hill h = new MapRules.Hill();
            h.x = sp.getX() + 0.5;
            h.y = sp.getY();
            h.z = sp.getZ() + 0.5;
            h.r = 8;
            hills.add(h);
            say("§eNo hills set for this map: using a temporary hill at world spawn. (/match map addhill <radius>)");
        }
        List<P> list = new ArrayList<>(players.values());
        Collections.shuffle(list, RNG);
        int i = 0;
        for (P p : list) {
            p.kills = 0;
            p.deaths = 0;
            p.dead = false;
            p.botTeam = false;
            p.team = mode.teams ? (i++ % 2) : -1;
        }
        score[0] = 0;
        score[1] = 0;
        timeLeft = rules.timeLimit;
        warmupLeft = LobbyConfig.get().warmup;
        hillIdx = 0;
        hillLeft = rules.hillSeconds;
        try {
            MapReset.arm();
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("map reset arm failed", t);
        }
        CodCompat.matchStart();
        MatchEnv.begin(s, "lobby");
        phase = Phase.LIVE;
        for (P p : list) respawn(s, p);
        if (botsPerTeam > 0) {
            ServerPlayer owner = null;
            for (P p : list) {
                owner = s.getPlayerList().getPlayer(p.id);
                if (owner != null) break;
            }
            if (owner != null) {
                String r = BotBridge.start(s, owner, botsPerTeam, mode.teams);
                if (!r.isEmpty()) say("§7" + r);
                placeBots(s, true);
            }
        }
        for (P p : list) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) WarmupSync.send(sp, warmupLeft);
        }
        syncTeams(s);
        say("§6MATCH START: §f" + mode + " §7on " + map.name + " - first to " + rules.scoreLimit
                + (mode == Mode.FFA ? " kills" : " points") + " or " + fmt(rules.timeLimit));
    }

    private static void end(MinecraftServer s, String reason) {
        if (phase != Phase.LIVE) return;
        phase = Phase.ENDED;
        CodCompat.matchEnd();
        MatchEnv.end(s, "lobby");
        BotBridge.stop(s);
        endLeft = LobbyConfig.get().endScreen;
        int winTeam = -1;
        P top = null;
        if (mode.teams) {
            if (score[0] > score[1]) winTeam = 0;
            else if (score[1] > score[0]) winTeam = 1;
        } else {
            for (P p : players.values()) if (top == null || p.kills > top.kills) top = p;
        }
        List<P> sorted = new ArrayList<>(players.values());
        sorted.sort((a, b) -> b.kills - a.kills);
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp == null) continue;
            normal(sp);
            if (mode.teams) {
                if (winTeam < 0) title(sp, "DRAW", "RED " + score[0] + " - " + score[1] + " BLUE", 0xFFFFFF);
                else if (p.team == winTeam) title(sp, "VICTORY", "RED " + score[0] + " - " + score[1] + " BLUE", 0x55FF55);
                else title(sp, "DEFEAT", "RED " + score[0] + " - " + score[1] + " BLUE", 0xFF5555);
            } else if (top != null && p == top) {
                title(sp, "VICTORY", top.kills + " kills", 0x55FF55);
            } else {
                title(sp, "MATCH OVER", top == null ? "" : top.name + " won with " + top.kills + " kills", 0xFFB400);
            }
        }
        StringBuilder b = new StringBuilder("§6MATCH OVER §7(" + reason + ")");
        int n = 0;
        for (P p : sorted) {
            if (n++ >= 8) break;
            b.append("\n§f").append(n).append(". ").append(p.name).append("  §7K ").append(p.kills).append("  D ").append(p.deaths);
        }
        say(b.toString());
    }

    private static void back(MinecraftServer s) {
        resetMap(s);
        LobbyConfig cfg = LobbyConfig.get();
        if (cfg.autoRotate) mode = nextMode();
        for (P p : players.values()) {
            p.kills = 0;
            p.deaths = 0;
            p.dead = false;
            p.team = -1;
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) {
                normal(sp);
                toLobby(sp);
            }
        }
        phase = Phase.WAITING;
        refresh(s);
        say("§7Back in the lobby. Next mode: §f" + mode);
    }

    private static void resetMap(MinecraftServer s) {
        try {
            MapReset.begin(s);
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("map reset failed", t);
        }
    }

    private static Mode nextMode() {
        List<String> rot = LobbyConfig.get().rotation;
        int idx = -1;
        for (int i = 0; i < rot.size(); i++) if (rot.get(i).equalsIgnoreCase(mode.name())) idx = i;
        for (int k = 1; k <= rot.size(); k++) {
            Mode m = Mode.parse(rot.get((idx + k + rot.size()) % rot.size()));
            if (m != null && map.allows(m.name())) return m;
        }
        return mode;
    }

    // ---------------------------------------------------------------- tick

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || phase == Phase.OFF) return;
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return;
        now++;
        if (phase == Phase.LIVE) {
            for (P p : new ArrayList<>(players.values())) {
                if (p.dead && now >= p.respawnAt) respawn(s, p);
                else if (!p.dead) {
                    ServerPlayer lp = s.getPlayerList().getPlayer(p.id);
                    if (lp != null) {
                        CodCompat.noChute(lp);
                        lockHotbar(lp);
                        if (warmupLeft > 0 && !(lp.getX() == p.fx && lp.getZ() == p.fz)) {
                            double dx = lp.getX() - p.fx, dz = lp.getZ() - p.fz;
                            if (dx * dx + dz * dz > 0.04) lp.teleportTo(p.fx, lp.getY(), p.fz);
                        }
                    }
                }
            }
        }
        MatchEnv.keep(s);
        if (now % 20 == 0) second(s);
    }

    private static void second(MinecraftServer s) {
        LobbyConfig cfg = LobbyConfig.get();
        switch (phase) {
            case WAITING -> {
                if (!players.isEmpty() && players.size() >= rules.minPlayers) {
                    countdown = cfg.lobbyCountdown;
                    phase = Phase.COUNTDOWN;
                } else {
                    bar("§eLOBBY §7" + mode + "  players §f" + players.size() + "§7/" + rules.maxPlayers + "  (need " + rules.minPlayers + ")");
                }
            }
            case COUNTDOWN -> {
                if (players.size() < rules.minPlayers) {
                    phase = Phase.WAITING;
                } else if (--countdown <= 0) {
                    begin(s);
                } else {
                    bar("§aSTARTING §f" + mode + " §ain §f" + countdown + "§7  players " + players.size());
                }
            }
            case LIVE -> live(s);
            case ENDED -> {
                if (--endLeft <= 0) back(s);
            }
            default -> {}
        }
    }

    private static void live(MinecraftServer s) {
        placeBots(s, warmupLeft > 0);
        syncTeams(s);
        if (warmupLeft > 0) {
            warmupLeft--;
            if (warmupLeft == 0) {
                BotBridge.thaw(s);
                for (P p : players.values()) {
                    p.protectUntil = now + 40;
                    ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
                    if (sp != null) {
                        sp.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                        sp.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
                        title(sp, "GO", mode.toString(), 0xFFB400);
                    }
                }
            } else {
                for (P p : players.values()) {
                    ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
                    if (sp == null || p.dead) continue;
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 255, false, false, false));
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.JUMP, 60, 128, false, false, false));
                }
                bar("§eGET READY §f" + warmupLeft + "  §7" + mode);
            }
            return;
        }
        timeLeft--;
        if (mode == Mode.HARDPOINT) hardpoint(s);
        if (phase != Phase.LIVE) return;
        if (timeLeft <= 0) {
            end(s, "time up");
            return;
        }
        hud(s, "");
    }

    private static void hardpoint(MinecraftServer s) {
        if (hills.isEmpty()) return;
        if (--hillLeft <= 0) {
            hillIdx = (hillIdx + 1) % hills.size();
            hillLeft = rules.hillSeconds;
            say("§eThe hill moved (" + (hillIdx + 1) + "/" + hills.size() + ")");
        }
        MapRules.Hill h = hills.get(hillIdx);
        int r = 0, b = 0;
        for (P p : players.values()) {
            if (p.dead || p.team < 0) continue;
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp == null) continue;
            double dx = sp.getX() - h.x, dz = sp.getZ() - h.z;
            if (dx * dx + dz * dz <= h.r * h.r && Math.abs(sp.getY() - h.y) <= 8) {
                if (p.team == 0) r++;
                else b++;
            }
        }
        String st = "§7hill empty";
        if (r > 0 && b == 0) {
            st = "§cRED holds";
            addScore(s, 0, 1);
        } else if (b > 0 && r == 0) {
            st = "§9BLUE holds";
            addScore(s, 1, 1);
        } else if (r > 0) {
            st = "§eCONTESTED";
        }
        ring(s, h);
        hud(s, "  §eHILL " + (hillIdx + 1) + " §7(" + hillLeft + "s) " + st);
    }

    private static void ring(MinecraftServer s, MapRules.Hill h) {
        ServerLevel lv = s.overworld();
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24.0;
            lv.sendParticles(ParticleTypes.END_ROD, h.x + Math.cos(a) * h.r, h.y + 0.6, h.z + Math.sin(a) * h.r, 1, 0, 0.3, 0, 0.0);
        }
    }

    private static void hud(MinecraftServer s, String extra) {
        String line;
        if (mode.teams) {
            line = "§cRED " + score[0] + " §7- §9" + score[1] + " BLUE   §f" + fmt(timeLeft) + "  §7to " + rules.scoreLimit + extra;
        } else {
            P top = null;
            for (P p : players.values()) if (top == null || p.kills > top.kills) top = p;
            line = "§6FFA  §f" + fmt(timeLeft) + "  §7leader " + (top == null ? "-" : top.name + " " + top.kills) + " / " + rules.scoreLimit;
        }
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp == null) continue;
            if (p.dead) {
                long left = Math.max(0, (p.respawnAt - now + 19) / 20);
                sp.displayClientMessage(Component.literal("§cRESPAWN IN §f" + left + "  §7" + line), true);
            } else if (mode == Mode.FFA) {
                sp.displayClientMessage(Component.literal(line + "  §7you " + p.kills), true);
            } else {
                sp.displayClientMessage(Component.literal(line), true);
            }
        }
    }

    // ---------------------------------------------------------------- spawn, death, damage

    private static MapRules.Pt pickSpawn(MinecraftServer s, P p) {
        List<MapRules.Pt> list = !mode.teams ? map.ffa : (p.team == 0 ? map.red : map.blue);
        if (list.isEmpty()) {
            if (!warnedNoSpawns) {
                warnedNoSpawns = true;
                say("§eNo spawns set for this map: using world spawn. Use /match map setspawn red|blue|ffa");
            }
            BlockPos w = s.overworld().getSharedSpawnPos();
            return new MapRules.Pt(w.getX() + 0.5 + (RNG.nextDouble() - 0.5) * 6, w.getY(), w.getZ() + 0.5 + (RNG.nextDouble() - 0.5) * 6, 0f);
        }
        double bestScore = -1;
        MapRules.Pt best = list.get(0);
        for (MapRules.Pt c : list) {
            double md = 1e9;
            for (P o : players.values()) {
                if (o == p || o.dead || (mode.teams && o.team == p.team)) continue;
                ServerPlayer other = s.getPlayerList().getPlayer(o.id);
                if (other == null) continue;
                md = Math.min(md, other.distanceToSqr(c.x, c.y, c.z));
            }
            double sc = md + RNG.nextDouble() * 25;
            if (sc > bestScore) {
                bestScore = sc;
                best = c;
            }
        }
        return best;
    }

    private static void placeBots(MinecraftServer s, boolean freeze) {
        if (botsPerTeam <= 0) return;
        BotBridge.place(s, freeze, team -> {
            P tmp = new P();
            tmp.id = UUID.randomUUID();
            tmp.team = team < 0 ? 1 : team;
            MapRules.Pt pt = pickSpawn(s, tmp);
            return new double[]{pt.x, pt.y, pt.z, pt.yaw};
        });
    }

    private static void syncTeams(MinecraftServer s) {
        java.util.List<UUID> ids = new ArrayList<>();
        java.util.List<Byte> ts = new ArrayList<>();
        for (P p : players.values()) {
            if (p.dead) continue;
            ids.add(p.id);
            ts.add((byte) (mode.teams ? p.team : -1));
        }
        if (botsPerTeam > 0) BotBridge.collect(s, ids, ts, mode.teams);
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) TeamSync.send(sp, ids, ts);
        }
    }

    private static void respawn(MinecraftServer s, P p) {
        ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
        if (sp == null) return;
        p.dead = false;
        p.protectUntil = now + 60;
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.removeAllEffects();
        sp.clearFire();
        sp.fallDistance = 0;
        MapRules.Pt pt = pickSpawn(s, p);
        sp.teleportTo(s.overworld(), pt.x, pt.y, pt.z, pt.yaw, 0f);
        p.fx = pt.x;
        p.fy = pt.y;
        p.fz = pt.z;
        if (botsPerTeam > 0 && !p.botTeam) {
            p.botTeam = true;
            BotBridge.assign(sp, mode.teams ? p.team : 0);
        }
        equip(sp);
        HotbarSync.send(sp, true);
        lockHotbar(sp);
    }

    private static void equip(ServerPlayer sp) {
        try {
            MinecraftServer s = sp.getServer();
            if (s == null) return;
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                    "mwloadout equip " + sp.getGameProfile().getName());
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("loadout equip skipped", t);
        }
    }

    /** Match hotbar is 5 slots (primary, secondary, melee, tactical, lethal). Anything else selected jumps back inside. */
    private static void lockHotbar(ServerPlayer sp) {
        int sel = sp.getInventory().selected;
        if (sel < HotbarClient.SLOTS) return;
        int to = sel == HotbarClient.SLOTS ? 0 : HotbarClient.SLOTS - 1;
        sp.getInventory().selected = to;
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(to));
    }

    private static void toLobby(ServerPlayer sp) {
        MinecraftServer s = sp.getServer();
        if (s == null || map == null || map.lobby == null) return;
        sp.setGameMode(GameType.SURVIVAL);
        sp.teleportTo(s.overworld(), map.lobby.x, map.lobby.y, map.lobby.z, map.lobby.yaw, 0f);
    }

    private static void normal(ServerPlayer sp) {
        HotbarSync.send(sp, false);
        if (botsPerTeam > 0) BotBridge.assign(sp, -1);
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
    }

    private static void addScore(MinecraftServer s, int team, int n) {
        score[team] += n;
        if (score[team] >= rules.scoreLimit) end(s, (team == 0 ? "RED" : "BLUE") + " reached " + rules.scoreLimit);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (phase == Phase.LIVE && BotBridge.isBot(e.getEntity())) {
            Entity bk = e.getSource().getEntity();
            MinecraftServer bs = ServerLifecycleHooks.getCurrentServer();
            if (bk instanceof ServerPlayer kp && bs != null) {
                P pk = players.get(kp.getUUID());
                int bt = BotBridge.teamOf(e.getEntity());
                if (pk != null && !(mode.teams && pk.team == bt)) {
                    pk.kills++;
                    kp.displayClientMessage(Component.literal("§a+1 §7bot"), true);
                    if (mode == Mode.TDM) addScore(bs, pk.team, 1);
                    else if (mode == Mode.FFA && pk.kills >= rules.scoreLimit) end(bs, pk.name + " reached " + rules.scoreLimit + " kills");
                }
            }
            return;
        }
        if (phase != Phase.LIVE || !(e.getEntity() instanceof ServerPlayer victim)) return;
        P pv = players.get(victim.getUUID());
        if (pv == null) return;
        MinecraftServer s = victim.getServer();
        if (s == null) return;
        e.setCanceled(true);
        victim.setHealth(victim.getMaxHealth());
        victim.removeAllEffects();
        victim.clearFire();
        pv.dead = true;
        pv.deaths++;
        pv.respawnAt = now + Math.max(1, rules.respawn) * 20L;
        victim.setGameMode(GameType.SPECTATOR);
        Entity k = e.getSource().getEntity();
        if (k instanceof ServerPlayer kp && kp != victim) {
            P pk = players.get(kp.getUUID());
            if (pk != null && !(mode.teams && pk.team == pv.team)) {
                pk.kills++;
                kp.displayClientMessage(Component.literal("§a+1 §7" + pv.name), true);
                if (mode == Mode.TDM) addScore(s, pk.team, 1);
                else if (mode == Mode.FFA && pk.kills >= rules.scoreLimit) end(s, pk.name + " reached " + rules.scoreLimit + " kills");
            }
        } else if (BotBridge.isBot(k) && mode == Mode.TDM) {
            int bt = BotBridge.teamOf(k);
            if (bt >= 0 && bt != pv.team) addScore(s, bt, 1);
        }
    }

    private static boolean blocked(LivingEntity victim, DamageSource src) {
        if (phase == Phase.OFF || !(victim instanceof ServerPlayer v)) return false;
        P pv = players.get(v.getUUID());
        if (pv == null || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (phase != Phase.LIVE) return true;
        if (warmupLeft > 0 || pv.dead || now < pv.protectUntil) return true;
        Entity a = src.getEntity();
        if (a instanceof ServerPlayer ap && ap != v) {
            P pa = players.get(ap.getUUID());
            if (pa != null) return pa.dead || (mode.teams && pa.team == pv.team);
        }
        return false;
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (blocked(e.getEntity(), e.getSource())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (blocked(e.getEntity(), e.getSource())) e.setCanceled(true);
    }

    // ---------------------------------------------------------------- players coming and going

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (phase == Phase.OFF || !LobbyConfig.get().autoJoin || !(e.getEntity() instanceof ServerPlayer sp)) return;
        sp.sendSystemMessage(Component.literal("[match] " + join(sp)));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (phase == Phase.OFF || !(e.getEntity() instanceof ServerPlayer sp)) return;
        if (players.remove(sp.getUUID()) != null && sp.getServer() != null) afterLeave(sp.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        CodCompat.matchEnd();
        phase = Phase.OFF;
        players.clear();
        map = null;
        MapRules.forget();
        LobbyConfig.reload();
    }

    // ---------------------------------------------------------------- helpers

    private static int teamCount(int t) {
        int n = 0;
        for (P p : players.values()) if (p.team == t) n++;
        return n;
    }

    private static int smallerTeam() {
        return teamCount(0) <= teamCount(1) ? 0 : 1;
    }

    private static String fmt(int sec) {
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }

    private static void say(String m) {
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return;
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) sp.sendSystemMessage(Component.literal(m));
        }
    }

    private static void bar(String m) {
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return;
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) sp.displayClientMessage(Component.literal(m), true);
        }
    }

    private static void title(ServerPlayer sp, String t, String sub, int rgb) {
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t).withStyle(Style.EMPTY.withColor(rgb))));
    }
}
