package com.shooterlab.hub.br;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/**
 * Starts a CodModes WARZONE match by itself after a battle royale map was opened from the hub:
 * waits a few seconds for the player, then calls MatchManager.startMatch(level, map, WARZONE).
 * The plane ride, jump, parachute, zone and crates then run from the existing systems.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class BrQuickStart {
    private static int countdown = -1;

    private BrQuickStart() {}

    public static void request() {
        countdown = 120;
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || countdown < 0) return;
        MinecraftServer server = e.getServer();
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        if (--countdown > 0) return;
        countdown = -1;
        try {
            ServerLevel level = server.overworld();
            Class<?> storage = Class.forName("com.dlt.data.MapStorage");
            Class<?> mm = Class.forName("com.dlt.manager.MatchManager");
            Class<?> modeCls = Class.forName("com.dlt.manager.MatchManager$GameMode");
            Class<?> mapCls = Class.forName("com.dlt.data.MapData");
            Set<String> names = (Set<String>) storage.getMethod("getAllMapNames", boolean.class).invoke(null, true);
            if (names.isEmpty()) {
                storage.getMethod("loadAll", ServerLevel.class).invoke(null, level);
                names = (Set<String>) storage.getMethod("getAllMapNames", boolean.class).invoke(null, true);
            }
            if (names.isEmpty()) {
                tell(server, "No battle royale map data in this world (codmodes_maps). Download the latest maps.");
                return;
            }
            Object map = storage.getMethod("get", String.class).invoke(null, names.iterator().next());
            Object warzone = Enum.valueOf((Class<Enum>) modeCls.asSubclass(Enum.class), "WARZONE");
            mm.getMethod("startMatch", ServerLevel.class, mapCls, modeCls).invoke(null, level, map, warzone);
            tell(server, "Battle Royale is starting: board the plane, jump any time, stay inside the circle.");
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("BR quick start failed", t);
            tell(server, "Battle Royale could not start (see log).");
        }
    }

    private static void tell(MinecraftServer server, String msg) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(Component.literal("[Shooter] " + msg));
    }
}
