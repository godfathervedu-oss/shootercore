package com.shooterlab.hub.match;

import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.border.MapBorder;
import com.shooterlab.hub.lobby.CodCompat;
import com.shooterlab.hub.zone.ZoneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Glue to CodModes: watches its MatchManager. Match starts: the map reset journal arms, and in WARZONE the round zone starts.
 * Match ends: zone stops and, a few seconds later, the map is put back.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class MatchWatcher {
    private static final int RESET_DELAY_TICKS = 160;
    private static boolean was, looked, noBr;
    private static int resetIn = -1;
    private static Method isRunning;
    private static Field gameMode, currentMap;

    private static void look() {
        looked = true;
        try {
            Class<?> mm = Class.forName("com.dlt.manager.MatchManager");
            isRunning = mm.getMethod("isRunning");
            gameMode = mm.getDeclaredField("gameMode");
            currentMap = mm.getDeclaredField("currentMap");
            gameMode.setAccessible(true);
            currentMap.setAccessible(true);
        } catch (Throwable t) { ShooterHub.LOGGER.warn("CodModes MatchManager not found: no match glue ({})", t.toString()); }
    }

    private static boolean running() {
        try { return isRunning != null && (Boolean) isRunning.invoke(null); } catch (Throwable t) { return false; }
    }

    private static String mode() {
        try { return String.valueOf(gameMode.get(null)); } catch (Throwable t) { return ""; }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return;
        if (!looked) look();
        boolean now = running();
        if (now && !was) onStart(s);
        if (!now && was) onEnd(s);
        was = now;
        if (now) MatchEnv.keep(s);
        if (now && noBr) {
            for (net.minecraft.server.level.ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (!p.isSpectator()) CodCompat.noChute(p);
            }
        }
        if (resetIn > 0 && --resetIn == 0) MapReset.begin(s);
    }

    private static void onStart(MinecraftServer s) {
        resetIn = -1;
        MapReset.arm();
        MatchEnv.begin(s, "codmodes");
        noBr = !mode().equals("WARZONE");
        if (noBr) CodCompat.matchStart();
        if (!mode().equals("WARZONE")) return;
        double cx, cz, r;
        if (MapBorder.active()) { cx = MapBorder.centerX(); cz = MapBorder.centerZ(); r = MapBorder.radius(); }
        else {
            try {
                Object map = currentMap.get(null);
                Field f1 = map.getClass().getDeclaredField("pos1"), f2 = map.getClass().getDeclaredField("pos2");
                f1.setAccessible(true);
                f2.setAccessible(true);
                BlockPos a = (BlockPos) f1.get(map), b = (BlockPos) f2.get(map);
                cx = (a.getX() + b.getX()) / 2.0;
                cz = (a.getZ() + b.getZ()) / 2.0;
                r = Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) / 2.0;
            } catch (Throwable t) { ShooterHub.LOGGER.warn("no zone area for this Warzone map"); return; }
        }
        if (r >= 20) ZoneManager.start(s.overworld(), cx, cz, r);
    }

    private static void onEnd(MinecraftServer s) {
        ZoneManager.stop(s);
        if (noBr) CodCompat.matchEnd();
        noBr = false;
        MatchEnv.end(s, "codmodes");
        resetIn = RESET_DELAY_TICKS;
        s.getPlayerList().broadcastSystemMessage(Component.literal("[map] Match over. The map resets in 8 seconds."), false);
    }
}
