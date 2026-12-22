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
        TDM(true), FFA(false), HARDPOINT(true), SND(true);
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
        double px, py, pz;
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

    private static final class B {
        UUID id;
        int team, kills, deaths;
        String name;
    }

    private static final Map<UUID, B> bots = new LinkedHashMap<>();
    private static final List<long[]> botQueue = new ArrayList<>();

    private static int botCount(int t) {
        int n = 0;
        for (B b : bots.values()) if (b.team == t) n++;
        return n;
    }

    private static ServerPlayer firstHuman(MinecraftServer s) {
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) return sp;
        }
        return null;
    }

    private static void spawnBot(MinecraftServer s, ServerPlayer exec, int team) {
        P fake = new P();
        fake.team = team;
        MapRules.Pt pt = pickSpawn(s, fake);
        Entity b = Bots.spawn(s, exec, team, pt.x, pt.y, pt.z, pt.yaw, warmupLeft > 0);
        if (b == null) return;
        B x = new B();
        x.id = b.getUUID();
        x.team = team;
        x.name = b.getName().getString();
        bots.put(x.id, x);
        TeamBoard.set(s, b, team);
    }

    private static void fillBots(MinecraftServer s) {
        LobbyConfig cfg = LobbyConfig.get();
        if (!mode.teams) return;
        ServerPlayer exec = firstHuman(s);
        if (exec == null) return;
        int wantRed, wantBlue;
        if (cfg.botsAlly >= 0 && cfg.botsEnemy >= 0) {
            P ep = players.get(exec.getUUID());
            int ally = ep != null && ep.team >= 0 ? ep.team : 0;
            wantRed = ally == 0 ? cfg.botsAlly : cfg.botsEnemy;
            wantBlue = ally == 0 ? cfg.botsEnemy : cfg.botsAlly;
        } else {
            int total = Math.min(cfg.botTotal, rules.maxPlayers) - players.size();
            if (total <= 0) return;
            wantRed = (total + 1) / 2;
            wantBlue = total / 2;
        }
        int guard = 0;
        while (botCount(0) < wantRed && guard++ < 40) spawnBot(s, exec, 0);
        while (botCount(1) < wantBlue && guard++ < 80) spawnBot(s, exec, 1);
        int want = wantRed + wantBlue;
        if (want > 0 && bots.isEmpty()) say("§cNo bots could be spawned. Is the bot mod (taczcsbot) installed? See latest.log.");
        else if (want > 0) say("§7Bots: " + bots.size() + "/" + want + " spawned (red " + botCount(0) + ", blue " + botCount(1) + ")");
    }

    /** nobody may leave the map: put them back at a respawn point of their team */
    private static void enforceBorder(MinecraftServer s) {
        if (map == null || map.border == null) return;
        MapRules.Border bd = map.border;
        for (P p : players.values()) {
            if (p.dead) continue;
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp == null || !bd.outside(sp.getX(), sp.getY(), sp.getZ())) continue;
            MapRules.Pt pt = pickSpawn(s, p);
            sp.teleportTo(s.overworld(), pt.x, pt.y, pt.z, pt.yaw, 0f);
            sp.displayClientMessage(Component.literal("§cStay inside the map"), true);
        }
        for (B b : bots.values()) {
            Entity e = s.overworld().getEntity(b.id);
            if (e == null || !bd.outside(e.getX(), e.getY(), e.getZ())) continue;
            P fake = new P();
            fake.team = b.team;
            MapRules.Pt pt = pickSpawn(s, fake);
            e.moveTo(pt.x, pt.y, pt.z, pt.yaw, 0f);
        }
    }

    private static void clearBots(MinecraftServer s) {
        Bots.discardAll(s, bots.keySet());
        bots.clear();
        botQueue.clear();
        Bots.free(s, false);
    }

    private static void joinTeam(MinecraftServer s, P p) {
        ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
        if (sp == null) return;
        if (mode.teams && p.team >= 0) {
            TeamBoard.set(s, sp, p.team);
            Bots.setPlayerTeam(s, sp, p.team);
        }
    }

    private static void leaveTeam(MinecraftServer s, ServerPlayer sp) {
        TeamBoard.clear(s, sp);
        Bots.setPlayerTeam(s, sp, -1);
    }

    /** a player picked a class (pick screen): set it as default and equip now. */
    public static void pick(ServerPlayer sp, int idx) {
        if (!players.containsKey(sp.getUUID())) return;
        LoadoutCompat.select(sp, idx);
        HotbarSync.send(sp, true);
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
        if (LobbyConfig.get().botTotal > 0 && mode.teams) r.minPlayers = 1;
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
            if (sp != null) {
                normal(sp);
                leaveTeam(s, sp);
            }
        }
        clearBots(s);
        players.clear();
        phase = Phase.OFF;
        CodCompat.matchEnd();
        MatchEnv.end(s, "lobby");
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
            joinTeam(s, x);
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
            phase = Phase.WAITING;
            return;
        }
        if (mode.teams && (teamCount(0) + botCount(0) == 0 || teamCount(1) + botCount(1) == 0)) end(s, "not enough players");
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
        sites = computeSites(s);
        sndRound = 0;
        sndAtk = 0;
        sndPhase = 0;
        sndSite = -1;
        sndPlant = 0;
        sndDefuse = 0;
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
        starting = true;
        startIdx[0] = 0;
        startIdx[1] = 0;
        phase = Phase.LIVE;
        for (P p : list) {
            LoadoutCompat.ensure(s.getPlayerList().getPlayer(p.id) == null ? null : s.getPlayerList().getPlayer(p.id));
            joinTeam(s, p);
            respawn(s, p);
        }
        clearBots(s);
        fillBots(s);
        starting = false;
        for (P p : list) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) PickOpen.send(sp, Math.max(3, Math.min(5, LobbyConfig.get().warmup - 2)));
        }
        say("§6MATCH START: §f" + mode + " §7on " + map.name + " - first to " + rules.scoreLimit
                + (mode == Mode.FFA ? " kills" : " points") + " or " + fmt(rules.timeLimit));
    }

    private static void end(MinecraftServer s, String reason) {
        if (phase != Phase.LIVE) return;
        phase = Phase.ENDED;
        CodCompat.matchEnd();
        MatchEnv.end(s, "lobby");
        endLeft = LobbyConfig.get().endScreen;
        Bots.freeze(s, bots.keySet(), true);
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
        clearBots(s);
        LobbyConfig cfg = LobbyConfig.get();
        if (cfg.autoRotate) mode = nextMode();
        for (P p : players.values()) {
            p.kills = 0;
            p.deaths = 0;
            p.dead = false;
            p.team = -1;
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) {
                leaveTeam(s, sp);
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
                        if (warmupLeft > 0 && lp.distanceToSqr(p.px, p.py, p.pz) > 0.25) {
                            lp.teleportTo(s.overworld(), p.px, p.py, p.pz, lp.getYRot(), lp.getXRot());
                        }
                    }
                }
            }
            if (now % 10 == 0) enforceBorder(s);
            if (warmupLeft == 0 && !botQueue.isEmpty()) {
                ServerPlayer ex = firstHuman(s);
                if (ex != null) {
                    for (int i = botQueue.size() - 1; i >= 0; i--) {
                        long[] q = botQueue.get(i);
                        if (now >= q[1]) {
                            botQueue.remove(i);
                            spawnBot(s, ex, (int) q[0]);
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
        if (warmupLeft > 0) {
            warmupLeft--;
            if (warmupLeft == 0) {
                Bots.freeze(s, bots.keySet(), false);
                if (mode == Mode.SND) sndGo();
                for (P p : players.values()) {
                    p.protectUntil = now + 40;
                    ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
                    if (sp != null) title(sp, "GO", mode.toString(), 0xFFB400);
                }
            } else {
                bar("§eGET READY §f" + warmupLeft + "  §7" + mode);
            }
            return;
        }
        if (mode == Mode.SND) {
            snd(s);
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

    // ------------------------------------------------------------------ Search and Destroy
    private static List<MapRules.Hill> sites = new ArrayList<>();
    private static int sndRound, sndAtk, sndPhase, sndTimer, sndPlant, sndDefuse, sndSite, sndOver;

    private static List<MapRules.Hill> computeSites(MinecraftServer s) {
        List<MapRules.Hill> out = new ArrayList<>();
        if (map.sites.size() >= 2) {
            out.addAll(map.sites);
        } else if (map.hills.size() >= 2) {
            out.add(map.hills.get(0));
            out.add(map.hills.get(map.hills.size() - 1));
        } else {
            BlockPos w = s.overworld().getSharedSpawnPos();
            for (int i = 0; i < 2; i++) {
                MapRules.Hill h = new MapRules.Hill();
                h.x = w.getX() + 0.5 + (i == 0 ? -14 : 14);
                h.z = w.getZ() + 0.5;
                h.y = s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) h.x, (int) h.z);
                out.add(h);
            }
        }
        for (MapRules.Hill h : out) if (h.r > 5) h.r = 4;
        return out;
    }

    private static int alive(int team) {
        int n = 0;
        for (P p : players.values()) if (p.team == team && !p.dead) n++;
        for (B b : bots.values()) if (b.team == team) n++;
        return n;
    }

    private static void sndGo() {
        sndPhase = 1;
        sndTimer = rules.timeLimit;
        sndPlant = 0;
        sndDefuse = 0;
        say("§6ROUND " + (sndRound + 1) + " §7- " + (sndAtk == 0 ? "§cRED" : "§9BLUE") + " §7attacks: crouch next to a site for 5 s to plant, defenders crouch on the bomb for 7 s to defuse. One life.");
    }

    private static int nearSite(ServerPlayer sp, int only) {
        for (int i = 0; i < sites.size(); i++) {
            if (only >= 0 && i != only) continue;
            MapRules.Hill h = sites.get(i);
            double dx = sp.getX() - h.x, dz = sp.getZ() - h.z;
            if (dx * dx + dz * dz <= 3.5 * 3.5 && Math.abs(sp.getY() - h.y) <= 3) return i;
        }
        return -1;
    }

    private static void snd(MinecraftServer s) {
        if (sites.isEmpty()) return;
        if (sndPhase == 3) {
            if (--sndOver <= 0) sndNextRound(s);
            return;
        }
        int def = 1 - sndAtk;
        timeLeft = sndTimer;
        if (sndPhase == 1) {
            sndTimer--;
            int site = -1;
            boolean humanAtk = false;
            for (P p : players.values()) {
                if (p.dead || p.team != sndAtk) continue;
                ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
                if (sp == null) continue;
                humanAtk = true;
                if (sp.isShiftKeyDown()) {
                    int n = nearSite(sp, -1);
                    if (n >= 0) site = n;
                }
            }
            if (site >= 0) {
                sndPlant++;
                bar("§ePLANTING §f" + sndPlant + "§7/5  SITE " + (char) ('A' + site));
                if (sndPlant >= 5) plant(s, site);
            } else {
                sndPlant = 0;
            }
            if (!humanAtk && botCount(sndAtk) > 0 && sndPhase == 1 && sndTimer <= rules.timeLimit * 0.6) plant(s, RNG.nextInt(sites.size()));
        } else if (sndPhase == 2) {
            sndTimer--;
            boolean humanDef = false, defusing = false;
            for (P p : players.values()) {
                if (p.dead || p.team != def) continue;
                ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
                if (sp == null) continue;
                humanDef = true;
                if (sp.isShiftKeyDown() && nearSite(sp, sndSite) >= 0) defusing = true;
            }
            if (defusing) {
                sndDefuse++;
                bar("§bDEFUSING §f" + sndDefuse + "§7/7");
                if (sndDefuse >= 7) {
                    roundEnd(s, def, "bomb defused");
                    return;
                }
            } else if (!humanDef && botCount(def) > 0) {
                if (++sndDefuse >= 15) {
                    roundEnd(s, def, "bomb defused");
                    return;
                }
            } else {
                sndDefuse = 0;
            }
            MapRules.Hill h = sites.get(sndSite);
            s.overworld().playSound(null, h.x, h.y, h.z, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 2f, sndTimer < 10 ? 2f : 1f);
            if (sndTimer <= 0) {
                s.overworld().sendParticles(ParticleTypes.EXPLOSION_EMITTER, h.x, h.y + 1, h.z, 1, 0, 0, 0, 0);
                s.overworld().playSound(null, h.x, h.y, h.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                        net.minecraft.sounds.SoundSource.BLOCKS, 4f, 1f);
                roundEnd(s, sndAtk, "bomb exploded");
                return;
            }
        }
        for (int i = 0; i < sites.size(); i++) ring(s, sites.get(i));
        int aa = alive(sndAtk), ad = alive(def);
        if (sndPhase == 1) {
            if (ad == 0) {
                roundEnd(s, sndAtk, "defenders eliminated");
                return;
            }
            if (aa == 0) {
                roundEnd(s, def, "attackers eliminated");
                return;
            }
            if (sndTimer <= 0) {
                roundEnd(s, def, "time ran out");
                return;
            }
        } else if (ad == 0) {
            roundEnd(s, sndAtk, "defenders eliminated");
            return;
        }
        hud(s, "  §7" + (sndAtk == 0 ? "§cRED" : "§9BLUE") + " atk  §fR" + (sndRound + 1) + "  §7alive " + aa + "v" + ad
                + (sndPhase == 2 ? "  §cBOMB " + (char) ('A' + sndSite) : ""));
    }

    private static void plant(MinecraftServer s, int site) {
        sndPhase = 2;
        sndSite = site;
        sndTimer = 45;
        sndDefuse = 0;
        say("§cBOMB PLANTED at SITE " + (char) ('A' + site) + " §7- defenders: crouch on it for 7 s to defuse (45 s).");
    }

    private static void roundEnd(MinecraftServer s, int winner, String reason) {
        sndPhase = 3;
        sndOver = 5;
        score[winner]++;
        sndRound++;
        say("§6ROUND " + sndRound + ": " + (winner == 0 ? "§cRED" : "§9BLUE") + " §6wins (" + reason + ")  §cRED " + score[0] + " §7- §9" + score[1] + " BLUE");
        for (P p : players.values()) {
            ServerPlayer sp = s.getPlayerList().getPlayer(p.id);
            if (sp != null) title(sp, p.team == winner ? "ROUND WON" : "ROUND LOST", "RED " + score[0] + " - " + score[1] + " BLUE", p.team == winner ? 0x55FF55 : 0xFF5555);
        }
        Bots.freeze(s, bots.keySet(), true);
        if (score[winner] >= rules.scoreLimit) {
            end(s, (winner == 0 ? "RED" : "BLUE") + " won " + score[winner] + " rounds");
            return;
        }
        if (sndRound == rules.scoreLimit) {
            sndAtk = 1 - sndAtk;
            say("§eSides swapped.");
        }
    }

    private static void sndNextRound(MinecraftServer s) {
        clearBots(s);
        warmupLeft = 5;
        sndPhase = 0;
        sndSite = -1;
        sndPlant = 0;
        sndDefuse = 0;
        starting = true;
        startIdx[0] = 0;
        startIdx[1] = 0;
        for (P p : players.values()) {
            p.dead = false;
            respawn(s, p);
        }
        fillBots(s);
        starting = false;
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
        for (B bb : bots.values()) {
            Entity be = s.overworld().getEntity(bb.id);
            if (be == null || !be.isAlive()) continue;
            double dx = be.getX() - h.x, dz = be.getZ() - h.z;
            if (dx * dx + dz * dz <= h.r * h.r && Math.abs(be.getY() - h.y) <= 8) {
                if (bb.team == 0) r++;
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
                sp.displayClientMessage(Component.literal((left > 9000 ? "§cELIMINATED  §7" : "§cRESPAWN IN §f" + left + "  §7") + line), true);
            } else if (mode == Mode.FFA) {
                sp.displayClientMessage(Component.literal(line + "  §7you " + p.kills), true);
            } else {
                sp.displayClientMessage(Component.literal(line), true);
            }
        }
    }

    // ---------------------------------------------------------------- spawn, death, damage

    private static boolean starting;
    private static final int[] startIdx = new int[2];

    private static MapRules.Pt pickSpawn(MinecraftServer s, P p) {
        if (starting && mode.teams && p.team >= 0) {
            List<MapRules.Pt> st = p.team == 0 ? map.startRed : map.startBlue;
            if (!st.isEmpty()) return st.get(startIdx[p.team]++ % st.size());
        }
        List<MapRules.Pt> list = !mode.teams ? map.ffa : (p.team == 0 ? map.red : map.blue);
        if (list.isEmpty()) {
            if (!warnedNoSpawns) {
                warnedNoSpawns = true;
                say("§eNo spawns set for this map: teams start 60 blocks apart around the world spawn. Use /match map setspawn red|blue|ffa");
            }
            BlockPos w = s.overworld().getSharedSpawnPos();
            double off = mode.teams ? (p.team == 0 ? -30 : 30) : (RNG.nextDouble() - 0.5) * 50;
            double fx = w.getX() + 0.5 + off + (RNG.nextDouble() - 0.5) * 8;
            double fz = w.getZ() + 0.5 + (RNG.nextDouble() - 0.5) * 8;
            int fy = s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(fx), (int) Math.floor(fz));
            return new MapRules.Pt(fx, fy, fz, mode.teams ? (p.team == 0 ? -90f : 90f) : 0f);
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
            for (P o : players.values()) {
                if (o == p || o.dead) continue;
                ServerPlayer near = s.getPlayerList().getPlayer(o.id);
                if (near != null && near.distanceToSqr(c.x, c.y, c.z) < 9) sc -= 5000;
            }
            for (B bb : bots.values()) {
                Entity be = s.overworld().getEntity(bb.id);
                if (be != null && be.distanceToSqr(c.x, c.y, c.z) < 9) sc -= 5000;
            }
            if (sc > bestScore) {
                bestScore = sc;
                best = c;
            }
        }
        return best;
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
        p.px = pt.x;
        p.py = pt.y;
        p.pz = pt.z;
        equip(sp);
        HotbarSync.send(sp, true);
        lockHotbar(sp);
    }

    private static void equip(ServerPlayer sp) {
        if (LoadoutCompat.apply(sp)) return;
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
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
    }

    private static void addScore(MinecraftServer s, int team, int n) {
        score[team] += n;
        if (score[team] >= rules.scoreLimit) end(s, (team == 0 ? "RED" : "BLUE") + " reached " + rules.scoreLimit);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (phase == Phase.LIVE && !(e.getEntity() instanceof ServerPlayer) && bots.containsKey(e.getEntity().getUUID())) {
            MinecraftServer bs = e.getEntity().getServer();
            if (bs != null) botDied(bs, e);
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
        pv.respawnAt = mode == Mode.SND ? Long.MAX_VALUE : now + Math.max(1, rules.respawn) * 20L;
        victim.setGameMode(GameType.SPECTATOR);
        if (Bots.isBot(e.getSource().getEntity())) creditKill(s, e.getSource().getEntity(), pv.team);
        Entity k = e.getSource().getEntity();
        if (k instanceof ServerPlayer kp && kp != victim) {
            P pk = players.get(kp.getUUID());
            if (pk != null && !(mode.teams && pk.team == pv.team)) {
                pk.kills++;
                kp.displayClientMessage(Component.literal("§a+1 §7" + pv.name), true);
                if (mode == Mode.TDM) addScore(s, pk.team, 1);
                else if (mode == Mode.FFA && pk.kills >= rules.scoreLimit) end(s, pk.name + " reached " + rules.scoreLimit + " kills");
            }
        }
    }

    private static void botDied(MinecraftServer s, LivingDeathEvent e) {
        B vb = bots.remove(e.getEntity().getUUID());
        if (vb == null) return;
        vb.deaths++;
        TeamBoard.clear(s, e.getEntity());
        creditKill(s, e.getSource().getEntity(), vb.team);
        if (mode != Mode.SND) botQueue.add(new long[]{vb.team, now + Math.max(1, rules.respawn) * 20L});
    }

    private static void creditKill(MinecraftServer s, Entity killer, int victimTeam) {
        if (killer instanceof ServerPlayer kp) {
            P pk = players.get(kp.getUUID());
            if (pk != null && !(mode.teams && pk.team == victimTeam)) {
                pk.kills++;
                kp.displayClientMessage(Component.literal("§a+1 kill"), true);
                if (mode == Mode.TDM) addScore(s, pk.team, 1);
            }
        } else if (Bots.isBot(killer)) {
            B kb = bots.get(killer.getUUID());
            if (kb != null && kb.team != victimTeam) {
                kb.kills++;
                if (mode == Mode.TDM) addScore(s, kb.team, 1);
            }
        }
    }

    private static boolean botBlocked(LivingEntity victim, DamageSource src) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (phase != Phase.LIVE || warmupLeft > 0) return true;
        B bv = bots.get(victim.getUUID());
        Entity a = src.getEntity();
        if (bv == null || a == null) return false;
        if (a instanceof ServerPlayer ap) {
            P pa = players.get(ap.getUUID());
            return pa != null && mode.teams && pa.team == bv.team;
        }
        if (Bots.isBot(a)) {
            B ba = bots.get(a.getUUID());
            return ba != null && ba.team == bv.team;
        }
        return false;
    }

    private static boolean blocked(LivingEntity victim, DamageSource src) {
        if (phase != Phase.OFF && !(victim instanceof ServerPlayer) && bots.containsKey(victim.getUUID())) return botBlocked(victim, src);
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
        bots.clear();
        botQueue.clear();
        LoadoutCompat.forgetScan();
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
        return teamCount(0) + botCount(0) <= teamCount(1) + botCount(1) ? 0 : 1;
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
