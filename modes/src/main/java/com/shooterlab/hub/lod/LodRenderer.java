package com.shooterlab.hub.lod;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.border.BorderClient;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Multi-level far terrain. Baked tiles (5 detail levels) are drawn as a background layer behind the real chunks:
 * quadtree level choice by distance, frustum culling with an own long-range projection, distance culling and fog blending.
 * Real chunks draw on top, so the player sees the whole island from the plane while normal render distance stays low.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class LodRenderer {
    private static boolean enabled = true;
    private static boolean failed;
    private static int rangeBlocks = 4800;
    private static double detail = 2.2;           // higher = finer levels reach further
    private static double fovDeg = 70;
    private static LodMap map;
    private static String mapName = "";
    private static final Map<Long, LodTile> TILES = new HashMap<>();
    private static long frame;
    private static int visibleTiles, builtThisFrame;

    private LodRenderer() {}

    private static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return enabled && !failed && map != null && mc.level != null && mc.player != null;
    }

    public static boolean isActive() { return active(); }

    private static void ensureMap() {
        String n = BorderClient.mapName();
        if (n.isEmpty() && Minecraft.getInstance().getSingleplayerServer() != null) n = "@world";
        if (n.equals(mapName)) return;
        mapName = n;
        clear();
        map = null;
        if (n.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        List<Path> candidates = new ArrayList<>();
        if (mc.getSingleplayerServer() != null) {
            candidates.add(mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("lod"));
        }
        Path gd = mc.gameDirectory.toPath();
        for (String root : new String[]{"shooter_maps", "maps"}) {
            for (String group : new String[]{"BR", "multiplayer"}) {
                Path g = gd.resolve(root).resolve(group);
                if (!Files.isDirectory(g)) continue;
                try (var ds = Files.newDirectoryStream(g)) {
                    for (Path p : ds) {
                        Path meta = p.resolve("shooter_map.json");
                        if (Files.exists(meta) && Files.readString(meta).contains("\"" + n + "\"")) candidates.add(p.resolve("lod"));
                    }
                } catch (Exception ignored) {
                }
            }
        }
        for (Path p : candidates) {
            if (Files.exists(p.resolve("index.json"))) {
                map = LodMap.load(p);
                if (map != null) {
                    ShooterHub.LOGGER.info("LOD tiles loaded from {}", p);
                    break;
                }
            }
        }
    }

    private static void clear() {
        for (LodTile t : TILES.values()) t.close();
        TILES.clear();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        clear();
        map = null;
        mapName = "";
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov e) {
        fovDeg = e.getFOV();
    }

    /** blend the real chunks into the horizon over the whole LOD range instead of cutting them off at render distance */
    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog e) {
        if (!active() || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        if (e.getCamera().getFluidInCamera() != FogType.NONE) return;
        float far = rangeBlocks;
        e.setNearPlaneDistance(far * 0.55f);
        e.setFarPlaneDistance(far);
        e.setFogShape(FogShape.SPHERE);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        frame++;
        if (frame % 20 == 0 || mapName.isEmpty()) ensureMap();
        if (!active()) return;
        try {
            draw(e);
        } catch (Throwable t) {
            failed = true;
            ShooterHub.LOGGER.warn("LOD disabled after error", t);
        }
    }

    private static void draw(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        float aspect = (float) mc.getWindow().getWidth() / (float) Math.max(1, mc.getWindow().getHeight());
        Matrix4f proj = new Matrix4f().setPerspective((float) Math.toRadians(fovDeg), aspect, 2.0f, rangeBlocks * 1.25f + 600f);
        Matrix4f rot = new Matrix4f(e.getPoseStack().last().pose());
        FrustumIntersection fi = new FrustumIntersection(new Matrix4f(proj).mul(rot));
        Matrix4f mv = new Matrix4f(rot).translate((float) -c.x, (float) -c.y, (float) -c.z);

        double nearCut = Math.max(64, mc.options.getEffectiveRenderDistance() * 16 * 0.5);
        List<long[]> chosen = new ArrayList<>();
        for (long key : map.level(map.levels)) {
            select(map.levels, LodMap.keyTx(key), LodMap.keyTz(key), c, fi, nearCut, chosen);
        }
        visibleTiles = chosen.size();

        ShaderInstance shader = GameRenderer.getRendertypeLeashShader();
        float[] oldFog = RenderSystem.getShaderFogColor();
        float oldStart = RenderSystem.getShaderFogStart(), oldEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(rangeBlocks * 0.55f);
        RenderSystem.setShaderFogEnd(rangeBlocks);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        builtThisFrame = 0;
        for (long[] n : chosen) {
            int k = (int) n[0], tx = (int) n[1], tz = (int) n[2];
            long key = LodMap.key(k, tx, tz);
            LodTile t = TILES.get(key);
            if (t == null) {
                if (builtThisFrame >= 4) continue;
                t = new LodTile(k, tx, tz);
                builtThisFrame++;
                if (!t.build(map)) {
                    TILES.put(key, t);
                    continue;
                }
                TILES.put(key, t);
            }
            t.lastUsed = frame;
            if (t.vb == null) continue;
            t.vb.bind();
            t.vb.drawWithShader(mv, proj, shader);
        }
        VertexBuffer.unbind();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
        RenderSystem.enableCull();
        RenderSystem.setShaderFogStart(oldStart);
        RenderSystem.setShaderFogEnd(oldEnd);
        RenderSystem.setShaderFogColor(oldFog[0], oldFog[1], oldFog[2], oldFog[3]);
        // real terrain uses a different depth range: start it with a clean depth buffer, colours stay
        RenderSystem.clear(256, Minecraft.ON_OSX);
        if (TILES.size() > 320) evict();
    }

    private static void select(int k, int tx, int tz, Vec3 cam, FrustumIntersection fi, double nearCut, List<long[]> out) {
        int[] hb = map.bounds(k, tx, tz);
        if (hb == null) return;
        double size = map.tileSize(k);
        double x0 = map.originX + tx * size, z0 = map.originZ + tz * size;
        double x1 = x0 + size, z1 = z0 + size;
        double dx = Math.max(Math.max(x0 - cam.x, 0), cam.x - x1);
        double dz = Math.max(Math.max(z0 - cam.z, 0), cam.z - z1);
        double dmin = Math.sqrt(dx * dx + dz * dz);
        if (dmin > rangeBlocks) return;
        double fx = Math.max(Math.abs(x0 - cam.x), Math.abs(x1 - cam.x)), fz = Math.max(Math.abs(z0 - cam.z), Math.abs(z1 - cam.z));
        if (Math.sqrt(fx * fx + fz * fz) < nearCut) return;
        float miny = (float) (hb[0] - 1.5 * k - 8 - cam.y), maxy = (float) (hb[1] + 4 - cam.y);
        if (!fi.testAab((float) (x0 - cam.x), miny, (float) (z0 - cam.z), (float) (x1 - cam.x), maxy, (float) (z1 - cam.z))) return;
        if (k > 1 && dmin < size * detail) {
            for (int a = 0; a < 2; a++) {
                for (int b = 0; b < 2; b++) select(k - 1, tx * 2 + a, tz * 2 + b, cam, fi, nearCut, out);
            }
        } else {
            out.add(new long[]{k, tx, tz});
        }
    }

    private static void evict() {
        List<Map.Entry<Long, LodTile>> list = new ArrayList<>(TILES.entrySet());
        list.sort((a, b) -> Long.compare(a.getValue().lastUsed, b.getValue().lastUsed));
        for (int i = 0; i < list.size() / 3; i++) {
            list.get(i).getValue().close();
            TILES.remove(list.get(i).getKey());
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("hublod")
                .then(Commands.literal("on").executes(c -> {
                    enabled = true;
                    failed = false;
                    return say(c.getSource(), "LOD on");
                }))
                .then(Commands.literal("off").executes(c -> {
                    enabled = false;
                    return say(c.getSource(), "LOD off");
                }))
                .then(Commands.literal("range").then(Commands.argument("blocks", IntegerArgumentType.integer(600, 12000)).executes(c -> {
                    rangeBlocks = IntegerArgumentType.getInteger(c, "blocks");
                    return say(c.getSource(), "LOD range " + rangeBlocks);
                })))
                .then(Commands.literal("detail").then(Commands.argument("x10", IntegerArgumentType.integer(10, 60)).executes(c -> {
                    detail = IntegerArgumentType.getInteger(c, "x10") / 10.0;
                    return say(c.getSource(), "LOD detail " + detail);
                })))
                .then(Commands.literal("bake").executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.getSingleplayerServer() == null || mc.player == null) return say(c.getSource(), "bake works in a world you host (single player or LAN host)");
                    Path world = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
                    double px = mc.player.getX(), pz = mc.player.getZ();
                    say(c.getSource(), "baking far terrain for this world in the background (only saved chunks are used)");
                    Thread t = new Thread(() -> {
                        try {
                            boolean ok = LodBaker.bake(world, world.resolve("lod"), px, pz, m -> mc.execute(() -> {
                                if (mc.player != null && m.startsWith("level")) mc.player.displayClientMessage(Component.literal("[LOD] " + m), true);
                            }));
                            mc.execute(() -> {
                                mapName = "";
                                if (mc.player != null) mc.player.displayClientMessage(Component.literal(ok ? "[LOD] done - far terrain is on. /hublod range <blocks> sets the distance." : "[LOD] nothing to bake yet"), false);
                            });
                        } catch (Throwable ex) {
                            ShooterHub.LOGGER.warn("LOD bake failed", ex);
                            mc.execute(() -> { if (mc.player != null) mc.player.displayClientMessage(Component.literal("[LOD] bake failed, see log"), false); });
                        }
                    }, "shooterhub-lod-bake");
                    t.setDaemon(true);
                    t.start();
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> say(c.getSource(),
                        "LOD " + (enabled ? "on" : "off") + (failed ? " (disabled by error)" : "") + ", map=" + (map == null ? "none" : mapName)
                                + ", range=" + rangeBlocks + ", tiles drawn=" + visibleTiles + ", cached=" + TILES.size()))));
    }

    private static int say(net.minecraft.commands.CommandSourceStack s, String m) {
        s.sendSuccess(() -> Component.literal(m), false);
        return 1;
    }
}
