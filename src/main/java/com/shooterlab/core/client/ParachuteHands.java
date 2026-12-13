package com.shooterlab.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** First person while freefalling / parachuting: both arms straight up at shoulder width, each gripping a toggle. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ParachuteHands {
    private static final ItemStack HANDLE = new ItemStack(Items.LEAD);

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
        float baseY = ClientConfig.HAND_HEIGHT.get() / 100.0F;
        float spread = ClientConfig.HAND_SPREAD.get() / 100.0F;
        float lean = ClientConfig.HAND_TILT.get();
        float depth = ClientConfig.HAND_DEPTH.get() / 100.0F;
        float sway = (float) Math.sin((p.tickCount + e.getPartialTick()) * 0.12F) * 0.012F;
        for (int s = -1; s <= 1; s += 2) {
            float f = s;
            ps.pushPose();
            ps.translate(f * spread, baseY + sway, -depth);
            ps.mulPose(Axis.YP.rotationDegrees(180.0F));
            ps.mulPose(Axis.ZP.rotationDegrees(f * lean));
            if (s > 0) r.renderRightHand(ps, buf, light, p); else r.renderLeftHand(ps, buf, light, p);
            ps.popPose();
            // toggle handle in the hand
            ps.pushPose();
            ps.translate(f * (spread + 0.3125F), baseY + sway + 0.72F, -depth);
            ps.mulPose(Axis.ZP.rotationDegrees(f * lean));
            ps.mulPose(Axis.ZP.rotationDegrees(90.0F));
            ps.scale(0.55F, 0.55F, 0.55F);
            mc.getItemRenderer().renderStatic(HANDLE, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
            ps.popPose();
        }
    }
}
