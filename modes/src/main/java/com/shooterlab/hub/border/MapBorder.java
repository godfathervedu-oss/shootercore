package com.shooterlab.hub.border;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.SkinNet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Invisible combat-area wall. Reads shooter_map.json from the world folder
 * ({"bounds":[minX,minZ,maxX,maxZ], "center":[x,z], "radius":r, ...}); players cannot leave the box.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class MapBorder {
    private static int minX, minZ, maxX, maxZ;
    private static boolean on;
    private static double centerX, centerZ, radius;
    private static String mapName = "", mapType = "";
    private static final java.util.List<int[]> POIS = new java.util.ArrayList<>();

    /** points of interest from shooter_map.json: {minX, maxX, minZ, maxZ, crates} */
    public static java.util.List<int[]> pois() { return POIS; }

    private MapBorder() {}

    public static boolean active() { return on; }
    public static double centerX() { return centerX; }
    public static double centerZ() { return centerZ; }
    public static double radius() { return radius; }
    public static String info() {
        return on ? String.format("border on: %s (%s) x %d..%d z %d..%d", mapName, mapType, minX, maxX, minZ, maxZ) : "no shooter_map.json in this world, border off";
    }

    public static void setEnabled(MinecraftServer server, boolean enabled) {
        on = enabled && maxX > minX;
        broadcast(server);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        on = false;
        Path p = e.getServer().getWorldPath(LevelResource.ROOT).resolve("shooter_map.json");
        if (!Files.exists(p)) return;
        try (Reader r = Files.newBufferedReader(p)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            JsonArray b = o.getAsJsonArray("bounds");
            minX = b.get(0).getAsInt(); minZ = b.get(1).getAsInt(); maxX = b.get(2).getAsInt(); maxZ = b.get(3).getAsInt();
            JsonArray c = o.getAsJsonArray("center");
            centerX = c.get(0).getAsDouble(); centerZ = c.get(1).getAsDouble();
            radius = o.get("radius").getAsDouble();
            mapName = o.has("name") ? o.get("name").getAsString() : "";
            mapType = o.has("type") ? o.get("type").getAsString() : "";
            POIS.clear();
            if (o.has("pois")) {
                for (var el : o.getAsJsonArray("pois")) {
                    JsonObject po = el.getAsJsonObject();
                    JsonArray rc = po.getAsJsonArray("rect");
                    POIS.add(new int[]{rc.get(0).getAsInt(), rc.get(2).getAsInt(), rc.get(1).getAsInt(), rc.get(3).getAsInt(), po.get("crates").getAsInt()});
                }
            }
            on = true;
            ShooterHub.LOGGER.info("map border loaded: {}", info());
        } catch (Exception ex) {
            ShooterHub.LOGGER.warn("shooter_map.json unreadable", ex);
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        on = false;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new BorderSync(on, minX, minZ, maxX, maxZ, mapName));
        }
    }

    private static void broadcast(MinecraftServer server) {
        SkinNet.CHANNEL.send(PacketDistributor.ALL.noArg(), new BorderSync(on, minX, minZ, maxX, maxZ, mapName));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !on) return;
        MinecraftServer server = e.getServer();
        long gt = server.overworld().getGameTime();
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isCreative() || sp.isSpectator() || sp.level().dimension() != Level.OVERWORLD) continue;
            double x = sp.getX(), z = sp.getZ();
            double nx = Math.max(minX + 0.3, Math.min(maxX + 0.7, x));
            double nz = Math.max(minZ + 0.3, Math.min(maxZ + 0.7, z));
            if (nx == x && nz == z) continue;
            Entity veh = sp.getVehicle();
            if (veh != null) {
                veh.setPos(nx, veh.getY(), nz);
                veh.setDeltaMovement(0, veh.getDeltaMovement().y, 0);
                veh.hurtMarked = true;
            } else {
                sp.connection.teleport(nx, sp.getY(), nz, sp.getYRot(), sp.getXRot());
                sp.setDeltaMovement(0, sp.getDeltaMovement().y, 0);
                sp.hurtMarked = true;
            }
            if (gt % 20 == 0) sp.displayClientMessage(Component.literal("RETURN TO THE COMBAT AREA"), true);
        }
    }
}
