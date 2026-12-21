package com.shooterlab.hub.hud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import com.mojang.blaze3d.platform.NativeImage;

/** Round-free top-down minimap: real terrain colours, turns with you, red dots = enemies, blue dots = your team. */
public final class Minimap {
    private static final int TEX = 64;
    private static DynamicTexture tex;
    private static ResourceLocation loc;
    private static int updX, updZ;
    private static long lastUpdate = -100;

    private Minimap() {}

    private static void update(Minecraft mc) {
        Level lv = mc.level;
        if (lv == null || mc.player == null) return;
        if (tex == null) {
            tex = new DynamicTexture(TEX, TEX, false);
            tex.setFilter(false, false);
            loc = mc.getTextureManager().register("shooterhub_minimap", tex);
        }
        NativeImage img = tex.getPixels();
        if (img == null) return;
        int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
        updX = px;
        updZ = pz;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int j = 0; j < TEX; j++) {
            for (int i = 0; i < TEX; i++) {
                int wx = px - TEX / 2 + i, wz = pz - TEX / 2 + j;
                int y = lv.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                int color = 0x14181D;
                if (y > lv.getMinBuildHeight()) {
                    BlockState st = lv.getBlockState(pos.set(wx, y, wz));
                    MapColor mcol = st.getMapColor(lv, pos);
                    int base = mcol == MapColor.NONE ? 0x2A2F36 : mcol.col;
                    int yn = lv.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz - 1) - 1;
                    float shade = 0.86f + Math.max(-3, Math.min(3, y - yn)) * 0.06f;
                    int r = Math.min(255, (int) (((base >> 16) & 255) * shade));
                    int g = Math.min(255, (int) (((base >> 8) & 255) * shade));
                    int b = Math.min(255, (int) ((base & 255) * shade));
                    color = (r << 16) | (g << 8) | b;
                }
                int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
                img.setPixelRGBA(i, j, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
        tex.upload();
    }

    private static void dot(GuiGraphics g, int x, int y, int color) {
        g.fill(x - 3, y - 3, x + 3, y + 3, 0xFF000000);
        g.fill(x - 2, y - 2, x + 2, y + 2, color);
    }

    public static void render(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        long now = mc.level.getGameTime();
        if (now - lastUpdate >= 10 || tex == null) {
            lastUpdate = now;
            update(mc);
        }
        if (tex == null) return;
        int size = Math.max(70, Math.min(110, Math.min(g.guiWidth(), g.guiHeight()) / 3));
        int x0 = 6, y0 = 6;
        float scale = size / 48f;
        double px = mc.player.getX(), pz = mc.player.getZ();
        float yaw = mc.player.getViewYRot(partial);
        double theta = Math.toRadians(180f - yaw);

        g.fill(x0 - 2, y0 - 2, x0 + size + 2, y0 + size + 2, 0xCC000000);
        g.enableScissor(x0, y0, x0 + size, y0 + size);
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x0 + size / 2f, y0 + size / 2f, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(180f - yaw));
        ps.translate((float) ((updX - px) * scale), (float) ((updZ - pz) * scale), 0);
        ps.scale(scale, scale, 1f);
        g.blit(loc, -TEX / 2, -TEX / 2, 0, 0, TEX, TEX, TEX, TEX);
        ps.popPose();

        int cx = x0 + size / 2, cy = y0 + size / 2;
        double cos = Math.cos(theta), sin = Math.sin(theta);
        boolean match = TeamData.active();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof net.minecraft.world.entity.LivingEntity) || !e.isAlive()) continue;
            int color;
            if (match) {
                Integer t = TeamData.team(e.getUUID());
                if (t == null) continue;
                color = TeamData.enemy(t) ? 0xFFE53935 : 0xFF42A5F5;
            } else {
                if (!(e instanceof net.minecraft.world.entity.player.Player)) continue;
                color = 0xFFDDDDDD;
            }
            double dx = e.getX() - px, dz = e.getZ() - pz;
            double rx = (dx * cos - dz * sin) * scale;
            double ry = (dx * sin + dz * cos) * scale;
            double lim = size / 2.0 - 4;
            double len = Math.sqrt(rx * rx + ry * ry);
            if (len > lim) {
                rx = rx / len * lim;
                ry = ry / len * lim;
            }
            dot(g, cx + (int) rx, cy + (int) ry, color);
        }
        g.disableScissor();
        // you: white arrow at the centre, always pointing up
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFFFFFF);
        g.fill(cx - 1, cy - 5, cx + 1, cy - 2, 0xFFFFB400);
        g.fill(x0 - 2, y0 - 2, x0 + size + 2, y0 - 1, 0xFFFFB400);
    }
}
