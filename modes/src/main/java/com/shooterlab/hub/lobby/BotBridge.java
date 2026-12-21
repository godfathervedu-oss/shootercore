package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Talks to the TACZ CS Bot mod (by reflection, so shooterhub still loads without it).
 * Bots only exist inside that mod's own practice session, so this starts it, gives the human players a team
 * (that is what makes bots treat the other side as enemies) and moves every new or respawned bot to its team spawn.
 */
public final class BotBridge {
    public interface Picker {
        double[] at(int team);
    }

    private static Class<?> bwd, teamC, botC;
    private static boolean broken;
    private static final Set<UUID> placed = new HashSet<>();

    private BotBridge() {}

    private static boolean init() {
        if (broken) return false;
        if (bwd != null) return true;
        try {
            bwd = Class.forName("com.taczcsbot.server.BotWorldData");
            teamC = Class.forName("com.taczcsbot.entity.BotTeam");
            botC = Class.forName("com.taczcsbot.entity.BotEntity");
            return true;
        } catch (Throwable t) {
            broken = true;
            ShooterHub.LOGGER.warn("bot mod not found, bots disabled", t);
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object teamEnum(String n) {
        return Enum.valueOf((Class<Enum>) teamC, n);
    }

    private static Object data(ServerLevel lv) throws Exception {
        return bwd.getMethod("get", ServerLevel.class).invoke(null, lv);
    }

    private static void setFreeRunning(Object d, boolean v) throws Exception {
        Field pf = bwd.getField("population");
        Object pop = pf.get(d);
        Field f;
        try {
            f = pop.getClass().getField("freeRunning");
        } catch (NoSuchFieldException e) {
            f = pop.getClass().getDeclaredField("freeRunning");
            f.setAccessible(true);
        }
        f.setBoolean(pop, v);
    }

    public static boolean isBot(Entity e) {
        return e != null && init() && botC.isInstance(e);
    }

    /** 0 = red, 1 = blue, -1 = unknown / not a bot */
    public static int teamOf(Entity e) {
        if (!isBot(e)) return -1;
        try {
            Object t = botC.getMethod("getBotTeam").invoke(e);
            String n = String.valueOf(t);
            return n.equals("RED") ? 0 : n.equals("BLUE") ? 1 : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Starts the bot session and adds bots. In free for all every bot is on one team against all humans. */
    public static String start(MinecraftServer s, ServerPlayer owner, int perTeam, boolean teams) {
        if (perTeam <= 0) return "";
        if (!init()) return "Bot mod (taczcsbot) not found: no bots.";
        try {
            ServerLevel lv = owner.serverLevel();
            Object d = data(lv);
            setFreeRunning(d, true);
            Method add = bwd.getMethod("addSessionBots", ServerLevel.class, teamC, ServerPlayer.class, int.class);
            int made = 0;
            if (teams) {
                made += (Integer) add.invoke(d, lv, teamEnum("RED"), owner, perTeam);
                made += (Integer) add.invoke(d, lv, teamEnum("BLUE"), owner, perTeam);
            } else {
                made += (Integer) add.invoke(d, lv, teamEnum("BLUE"), owner, perTeam * 2);
            }
            return made + " bots joined the match.";
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("bot start failed", t);
            return "Bots could not start (see log).";
        }
    }

    public static void stop(MinecraftServer s) {
        placed.clear();
        if (!init()) return;
        try {
            Object d = data(s.overworld());
            Method clear = bwd.getMethod("clearBots", ServerLevel.class);
            for (ServerLevel lv : s.getAllLevels()) clear.invoke(d, lv);
            setFreeRunning(d, false);
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("bot stop failed", t);
        }
    }

    /** the bot mod's team for a human: 0 red, 1 blue, anything else neutral */
    public static void assign(ServerPlayer p, int team) {
        if (!init()) return;
        try {
            Object d = data(p.serverLevel());
            bwd.getMethod("assignPlayerTeam", ServerPlayer.class, teamC)
                    .invoke(d, p, teamEnum(team == 0 ? "RED" : team == 1 ? "BLUE" : "NEUTRAL"));
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("bot team assign failed", t);
        }
    }

    private static List<Entity> allBots(MinecraftServer s) {
        List<Entity> out = new ArrayList<>();
        if (!init()) return out;
        for (ServerLevel lv : s.getAllLevels()) {
            for (Entity e : lv.getAllEntities()) if (botC.isInstance(e) && e.isAlive()) out.add(e);
        }
        return out;
    }

    /** Moves new / respawned bots to a team spawn. While freeze is true every bot stands still (match countdown). */
    public static void place(MinecraftServer s, boolean freeze, Picker pick) {
        for (Entity e : allBots(s)) {
            boolean fresh = placed.add(e.getUUID());
            if (fresh) {
                double[] p = pick.at(teamOf(e));
                e.moveTo(p[0], p[1], p[2], (float) p[3], 0f);
                if (e instanceof Mob m) m.getNavigation().stop();
            }
            if (freeze && e instanceof Mob m) m.setNoAi(true);
        }
    }

    public static void thaw(MinecraftServer s) {
        for (Entity e : allBots(s)) if (e instanceof Mob m) m.setNoAi(false);
    }

    /** uuid -> team (0/1) for every live bot, for the minimap and name tags */
    public static void collect(MinecraftServer s, List<UUID> ids, List<Byte> teams, boolean teamMode) {
        for (Entity e : allBots(s)) {
            ids.add(e.getUUID());
            teams.add((byte) (teamMode ? teamOf(e) : -1));
        }
    }
}
