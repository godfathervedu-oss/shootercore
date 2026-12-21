package com.shooterlab.hub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Team;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Health bar instead of hearts + hunger, radar minimap (enemy red, team blue), colored dots over heads. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class MatchHud {
    private static final int BLUE = 0xFF4DA3FF, RED = 0xFFFF3B30;
    private static final double RANGE = 55.0;

    private MatchHud() {}

    private static boolean survivalHud(Minecraft mc) {
        return mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator();
    }

    private static boolean inMatch(Entity e) {
        Team t = e.getTeam();
        return t != null && t.getName().startsWith("shooter_");
    }

    @SubscribeEvent
    public static void pre(RenderGuiOverlayEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!survivalHud(mc)) return;
        if (e.getOverlay() == VanillaGuiOverlay.PLAYER_HEALTH.type() || e.getOverlay() == VanillaGuiOverlay.FOOD_LEVEL.type()) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void post(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!survivalHud(mc) || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int sw = e.getWindow().getGuiScaledWidth(), sh = e.getWindow().getGuiScaledHeight();
        healthBar(g, mc, sw, sh);
        boolean xaero = net.minecraftforge.fml.ModList.get().isLoaded("xaerominimap");
        if (inMatch(mc.player)) minimap(g, mc, xaero ? sw - 86 : 8, 34, 78);
    }

    private static void healthBar(GuiGraphics g, Minecraft mc, int sw, int sh) {
        Player p = mc.player;
        float f = Math.max(0f, Math.min(1f, p.getHealth() / Math.max(1f, p.getMaxHealth())));
        int w = 182, h = 7, x = sw / 2 - 91, y = sh - 41;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xB0000000);
        g.fill(x, y, x + w, y + h, 0xFF22262C);
        int col = 0xFF000000 | ((int) (230 * (1 - f) + 25) << 16) | ((int) (190 * f + 40) << 8) | 0x30;
        g.fill(x, y, x + (int) (w * f), y + h, col);
        String t = Integer.toString((int) Math.ceil(p.getHealth()));
        g.drawString(mc.font, t, x + w / 2 - mc.font.width(t) / 2, y - 1, 0xFFFFFFFF, true);
    }

    private static void minimap(GuiGraphics g, Minecraft mc, int x, int y, int size) {
        Player me = mc.player;
        Team mine = me.getTeam();
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xCC000000);
        g.fill(x, y, x + size, y + size, 0x99101418);
        int cx = x + size / 2, cy = y + size / 2;
        g.fill(cx - 1, y, cx, y + size, 0x22FFFFFF);
        g.fill(x, cy - 1, x + size, cy, 0x22FFFFFF);
        double th = Math.toRadians(me.getYRot());
        double sin = Math.sin(th), cos = Math.cos(th);
        double scale = (size / 2.0 - 3) / RANGE;
        for (Entity en : mc.level.entitiesForRendering()) {
            if (en == me || !(en instanceof LivingEntity le) || !le.isAlive() || !inMatch(en)) continue;
            double dx = en.getX() - me.getX(), dz = en.getZ() - me.getZ();
            double u = dx * -cos + dz * -sin;
            double v = dx * -sin + dz * cos;
            double d = Math.sqrt(u * u + v * v);
            if (d > RANGE) {
                u = u / d * RANGE;
                v = v / d * RANGE;
            }
            int px = cx + (int) Math.round(u * scale), py = cy - (int) Math.round(v * scale);
            boolean friend = en.getTeam() != null && mine != null && en.getTeam().getName().equals(mine.getName());
            g.fill(px - 1, py - 1, px + 2, py + 2, friend ? BLUE : RED);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
        g.fill(cx, cy - 4, cx + 1, cy - 1, 0xFFFFFFFF);
    }

    @SubscribeEvent
    public static void overhead(RenderLivingEvent.Post<?, ?> e) {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity en = e.getEntity();
        if (mc.player == null || en == mc.player || !en.isAlive() || en.isInvisible()) return;
        if (!inMatch(en) || !inMatch(mc.player)) return;
        boolean friend = en.getTeam().getName().equals(mc.player.getTeam().getName());
        PoseStack ps = e.getPoseStack();
        Font f = mc.font;
        ps.pushPose();
        ps.translate(0, en.getBbHeight() + 0.55f, 0);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.04f, -0.04f, 0.04f);
        Matrix4f m = ps.last().pose();
        String dot = "\u25CF";
        f.drawInBatch(dot, -f.width(dot) / 2f, 0, friend ? BLUE : RED, false, m, e.getMultiBufferSource(),
                Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        if (mc.crosshairPickEntity == en) {
            String n = en.getName().getString();
            f.drawInBatch(n, -f.width(n) / 2f, -10, 0xFFFFFFFF, false, m, e.getMultiBufferSource(),
                    Font.DisplayMode.SEE_THROUGH, 0x40000000, 0xF000F0);
        }
        ps.popPose();
    }
}
