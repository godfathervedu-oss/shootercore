package com.shooterlab.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** First person while freefalling / parachuting: both arms are drawn raised, holding the parachute controls. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ParachuteHands {
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !CodArmorLink.present()) return;
        int st = CodArmorLink.state();
        if (st != 8 && st != 7) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        PoseStack ps = e.getPoseStack();
        MultiBufferSource buf = e.getMultiBufferSource();
        int light = e.getPackedLight();
        float height = ClientConfig.HAND_HEIGHT.get() / 100.0F;
        float spread = ClientConfig.HAND_SPREAD.get() / 100.0F;
        float tilt = ClientConfig.HAND_TILT.get();
        float t = (p.tickCount + e.getPartialTick()) * 0.12F;
        float sway = (float) Math.sin(t) * 0.015F;
        for (int s = -1; s <= 1; s += 2) {
            float f = s;
            ps.pushPose();
            ps.translate(f * (0.64F + spread), -0.6F + height + sway, -0.72F);
            ps.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
            ps.translate(f * -1.0F, 3.6F, 3.5F);
            ps.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
            ps.mulPose(Axis.XP.rotationDegrees(200.0F + tilt));
            ps.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
            ps.translate(f * 5.6F, 0.0F, 0.0F);
            if (s > 0) r.renderRightHand(ps, buf, light, p); else r.renderLeftHand(ps, buf, light, p);
            ps.popPose();
        }
    }
}
