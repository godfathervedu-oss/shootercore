package com.shooterlab.hub.border;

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
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Shows a red wall and a warning when the player is near the invisible combat-area edge. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class BorderClient {
    private static boolean on;
    private static double minX, minZ, maxX, maxZ;
    private static String name = "";

    public static String mapName() { return on ? name : ""; }

    private BorderClient() {}

    public static void receive(BorderSync m) {
        on = m.on();
        name = m.name();
        minX = m.minX(); minZ = m.minZ(); maxX = m.maxX() + 1.0; maxZ = m.maxZ() + 1.0;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        on = false;
    }

    private static double edgeDistance(double x, double z) {
        return Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.player == null) return;
        Vec3 cam = e.getCamera().getPosition();
        if (edgeDistance(cam.x, cam.z) > 28) return;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float y0 = (float) (cam.y - 40), y1 = (float) (cam.y + 70);
        float span = 60;
        float px = (float) cam.x, pz = (float) cam.z;
        if (cam.x - minX < 28) quad(bb, m, (float) minX, y0, pz - span, (float) minX, y1, pz + span, cam.x - minX);
        if (maxX - cam.x < 28) quad(bb, m, (float) maxX, y0, pz - span, (float) maxX, y1, pz + span, maxX - cam.x);
        if (cam.z - minZ < 28) quad(bb, m, px - span, y0, (float) minZ, px + span, y1, (float) minZ, cam.z - minZ);
        if (maxZ - cam.z < 28) quad(bb, m, px - span, y0, (float) maxZ, px + span, y1, (float) maxZ, maxZ - cam.z);
        Tesselator.getInstance().end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        ps.popPose();
    }

    private static void quad(BufferBuilder bb, Matrix4f m, float x1, float y0, float z1, float x2, float y1, float z2, double dist) {
        float a = (float) Math.max(0.05, 0.38 * (1.0 - dist / 28.0));
        bb.vertex(m, x1, y0, z1).color(1f, 0.15f, 0.1f, a).endVertex();
        bb.vertex(m, x2, y0, z2).color(1f, 0.15f, 0.1f, a).endVertex();
        bb.vertex(m, x2, y1, z2).color(1f, 0.15f, 0.1f, a).endVertex();
        bb.vertex(m, x1, y1, z1).color(1f, 0.15f, 0.1f, a).endVertex();
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.player == null || mc.options.hideGui) return;
        double d = edgeDistance(mc.player.getX(), mc.player.getZ());
        if (d > 10) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        String msg = "LEAVING COMBAT AREA  -  TURN BACK";
        int tw = mc.font.width(msg);
        g.fill(w / 2 - tw / 2 - 6, h / 2 + 30, w / 2 + tw / 2 + 6, h / 2 + 44, 0xAA000000);
        g.drawString(mc.font, msg, w / 2 - tw / 2, h / 2 + 33, 0xFFE5483B, false);
    }
}
