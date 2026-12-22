package com.shooterlab.hub.br;

import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.border.MapBorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;

/**
 * Battle royale loot density: when CodModes starts a WARZONE match, extra CodArmor supply crates are placed
 * around every point of interest of the map (cities and villages get many, quiet places few).
 * CodArmor removes them again when the match ends, because they go through its own spawner.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class BrLoot {
    private static boolean broken, started;
    private static Class<?> mm;
    private static Method spawn;

    private BrLoot() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || broken) return;
        MinecraftServer server = e.getServer();
        if (server.overworld().getGameTime() % 20 != 7) return;
        try {
            if (mm == null) {
                mm = Class.forName("com.dlt.manager.MatchManager");
                Class<?> crates = Class.forName("com.example.codarmormod.integration.WarzoneCrates");
                Class<?> be = Class.forName("com.example.codarmormod.block.entity.SupplyCrateBlockEntity");
                spawn = crates.getMethod("spawnInZone", ServerLevel.class, double[].class, int.class, be);
            }
            boolean running = (Boolean) mm.getMethod("isRunning").invoke(null);
            Object mode = mm.getMethod("getGameMode").invoke(null);
            boolean warzone = running && mode != null && "WARZONE".equals(mode.toString());
            if (warzone && !started) {
                List<int[]> pois = MapBorder.pois();
                if (pois.isEmpty()) return;
                started = true;
                int total = 0;
                for (int[] p : pois) {
                    List<?> placed = (List<?>) spawn.invoke(null, server.overworld(), new double[]{p[0], p[1], p[2], p[3]}, p[4], null);
                    total += placed.size();
                }
                ShooterHub.LOGGER.info("BR loot: {} crates around {} points of interest", total, pois.size());
                GroundLoot.scatter(server.overworld(), pois);
                GroundLoot.placeShops(server.overworld(), pois);
            } else if (!warzone && started) {
                started = false;
                GroundLoot.cleanup(server.overworld());
            }
        } catch (ClassNotFoundException | NoSuchMethodException ex) {
            broken = true;
        } catch (Throwable t) {
            broken = true;
            ShooterHub.LOGGER.warn("BR loot disabled", t);
        }
    }
}
