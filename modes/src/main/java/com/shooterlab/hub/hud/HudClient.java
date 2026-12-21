package com.shooterlab.hub.hud;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Health BAR (no hunger), minimap, team dots over heads and aim-only name tags. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class HudClient {
    private static final Matrix4f PROJ = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static Vec3 cam = Vec3.ZERO;
    private static boolean haveMatrix;

    private HudClient() {}

    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre e) {
        ResourceLocation id = e.getOverlay().id();
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null && mc.gameMode.canHurtPlayer()
                && (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id()) || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id()))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onOverlayPost(RenderGuiOverlayEvent.Post e) {
        if (!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        float hp = p.getHealth(), max = Math.max(1f, p.getMaxHealth());
        float pct = Math.max(0f, Math.min(1f, hp / max));
        int bw = 110, bh = 9;
        int x = w / 2 - 91, y = h - 38;
        g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xCC000000);
        g.fill(x, y, x + bw, y + bh, 0xFF1A1D22);
        int col = pct > 0.6f ? 0xFF43C463 : pct > 0.3f ? 0xFFFFB400 : 0xFFE5483B;
        int fillW = (int) (bw * pct);
        g.fill(x, y, x + fillW, y + bh, col);
        g.fill(x, y, x + fillW, y + 2, 0x55FFFFFF);
        g.drawString(mc.font, String.valueOf((int) Math.ceil(hp)), x + bw + 4, y + 1, 0xFFFFFFFF, true);
    }

    @SubscribeEvent
    public static void onLevelStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        PROJ.set(e.getProjectionMatrix());
        VIEW.set(e.getPoseStack().last().pose());
        cam = e.getCamera().getPosition();
        haveMatrix = true;
    }

    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent e) {
        if (TeamData.active() && TeamData.team(e.getEntity().getUUID()) != null) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        try {
            Minimap.render(g, e.getPartialTick());
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("minimap failed", t);
        }
        if (TeamData.active() && haveMatrix) markers(g, mc, e.getPartialTick());
    }

    private static void markers(GuiGraphics g, Minecraft mc, float pt) {
        int w = g.guiWidth(), h = g.guiHeight();
        Vec3 look = mc.player.getViewVector(pt).normalize();
        Vec3 eye = mc.player.getEyePosition(pt);
        Entity aimed = null;
        double best = 0.9985; // about 3 degrees
        for (Entity en : mc.level.entitiesForRendering()) {
            if (en == mc.player || !(en instanceof LivingEntity) || !en.isAlive()) continue;
            if (TeamData.team(en.getUUID()) == null) continue;
            Vec3 to = en.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist < 1 || dist > 90) continue;
            double d = look.dot(to.scale(1.0 / dist));
            if (d > best) {
                best = d;
                aimed = en;
            }
        }
        for (Entity en : mc.level.entitiesForRendering()) {
            if (en == mc.player || !(en instanceof LivingEntity) || !en.isAlive()) continue;
            Integer t = TeamData.team(en.getUUID());
            if (t == null) continue;
            Vec3 at = en.getPosition(pt).add(0, en.getBbHeight() + 0.45, 0).subtract(cam);
            Vector4f v = new Vector4f((float) at.x, (float) at.y, (float) at.z, 1f);
            VIEW.transform(v);
            PROJ.transform(v);
            if (v.w <= 0.01f) continue;
            float sx = (v.x / v.w * 0.5f + 0.5f) * w;
            float sy = (1f - (v.y / v.w * 0.5f + 0.5f)) * h;
            if (sx < -20 || sx > w + 20 || sy < -20 || sy > h + 20) continue;
            boolean enemy = TeamData.enemy(t);
            int color = enemy ? 0xFFE53935 : 0xFF42A5F5;
            int x = (int) sx, y = (int) sy;
            g.fill(x - 4, y - 4, x + 4, y + 4, 0xFF000000);
            g.fill(x - 3, y - 3, x + 3, y + 3, color);
            if (en == aimed) {
                String name = en.getDisplayName().getString();
                g.drawCenteredString(mc.font, name, x, y - 14, color);
            }
        }
    }
}
