package com.shooterlab.hub.zone;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Client side: round gas wall (not the square vanilla border), next-circle marker, timer HUD and gas vignette. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class ZoneClient {
    private static int phase;
    private static String dim = "";
    private static int stage, stageCount, ticksLeft, ticksTotal;
    private static double cx, cz, r, fx, fz, fr, tx, tz, tr;
    private static float dps;
    private static int anim;

    private ZoneClient() {}

    public static void receive(ZoneSync m) {
        phase = m.phase(); dim = m.dim(); stage = m.stage(); stageCount = m.stageCount();
        cx = m.cx(); cz = m.cz(); r = m.r(); fx = m.fx(); fz = m.fz(); fr = m.fr();
        tx = m.tx(); tz = m.tz(); tr = m.tr(); ticksLeft = m.ticksLeft(); ticksTotal = m.ticksTotal(); dps = m.dps();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        anim++;
        if (phase == ZoneManager.WAIT || phase == ZoneManager.SHRINK) {
            if (ticksLeft > 0) ticksLeft--;
            if (phase == ZoneManager.SHRINK && ticksTotal > 0) {
                double t = ZoneMath.ease(1.0 - (double) ticksLeft / ticksTotal);
                cx = ZoneMath.lerp(fx, tx, t);
                cz = ZoneMath.lerp(fz, tz, t);
                r = ZoneMath.lerp(fr, tr, t);
            }
        }
    }

    private static boolean here() {
        Minecraft mc = Minecraft.getInstance();
        return phase != ZoneManager.IDLE && mc.level != null && mc.player != null
                && mc.level.dimension().location().toString().equals(dim);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || !here()) return;
        float time = anim + e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        wall(m, cam, cx, cz, r, 220f, 12, 0.85f, 0.10f, 0.30f, 0.30f, time);
        if (phase == ZoneManager.WAIT && Math.abs(tr - r) > 1) {
            wall(m, cam, tx, tz, tr, 90f, 4, 1f, 1f, 1f, 0.16f, time);
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        ps.popPose();
    }

    /** vertical curtain on the circle edge, only the arc near the camera is drawn */
    private static void wall(Matrix4f m, Vec3 cam, double ccx, double ccz, double rad, float height, int bands,
                             float cr, float cg, float cb, float baseA, float time) {
        double theta0 = Math.atan2(cam.z - ccz, cam.x - ccx);
        double span = Math.min(Math.PI, 900.0 / Math.max(rad, 1.0));
        int segs = 96;
        double y0 = cam.y - height * 0.35;
        double bh = height / bands;
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < segs; i++) {
            double a1 = theta0 - span + 2 * span * i / segs;
            double a2 = theta0 - span + 2 * span * (i + 1) / segs;
            float x1 = (float) (ccx + Math.cos(a1) * rad), z1 = (float) (ccz + Math.sin(a1) * rad);
            float x2 = (float) (ccx + Math.cos(a2) * rad), z2 = (float) (ccz + Math.sin(a2) * rad);
            for (int j = 0; j < bands; j++) {
                float ya = (float) (y0 + j * bh), yb = (float) (y0 + (j + 1) * bh);
                float shimmer = 0.5f + 0.5f * (float) Math.sin(time * 0.08 + j * 0.9 + i * 0.35);
                float a = Math.min(0.6f, baseA * (0.6f + 0.8f * shimmer));
                bb.vertex(m, x1, ya, z1).color(cr, cg, cb, a).endVertex();
                bb.vertex(m, x2, ya, z2).color(cr, cg, cb, a).endVertex();
                bb.vertex(m, x2, yb, z2).color(cr, cg, cb, a).endVertex();
                bb.vertex(m, x1, yb, z1).color(cr, cg, cb, a).endVertex();
            }
        }
        Tesselator.getInstance().end();
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        if (!here()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        int secs = Math.max(0, ticksLeft / 20);
        String time = (secs / 60) + ":" + String.format("%02d", secs % 60);
        String line;
        if (phase == ZoneManager.WAIT) line = "CIRCLE " + stage + "/" + stageCount + "  CLOSES IN " + time;
        else if (phase == ZoneManager.SHRINK) line = "CIRCLE " + stage + "/" + stageCount + "  CLOSING " + time;
        else line = "FINAL CIRCLE";
        int tw = mc.font.width(line);
        g.fill(w / 2 - tw / 2 - 6, 4, w / 2 + tw / 2 + 6, 16, 0x99000000);
        g.drawString(mc.font, line, w / 2 - tw / 2, 6, 0xFFFFB400, false);
        double dx = mc.player.getX() - cx, dz = mc.player.getZ() - cz;
        double dist = Math.sqrt(dx * dx + dz * dz) - r;
        if (dist > 0) {
            int a = 0x18 + (int) (0x18 * (0.5 + 0.5 * Math.sin(anim * 0.2)));
            g.fill(0, 0, w, h, (a << 24) | 0xE01030);
            String msg = "IN THE GAS  -  " + (int) dist + "m TO SAFE ZONE";
            g.drawCenteredString(mc.font, msg, w / 2, 20, 0xFFE5483B);
        }
    }
}
