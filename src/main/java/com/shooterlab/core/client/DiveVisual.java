package com.shooterlab.core.client;

import com.mojang.math.Axis;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dolphin dive look: body leans from 40 degrees to horizontal in the air, and the camera shakes on landing. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class DiveVisual {
    private static boolean pushed;

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre e) {
        pushed = false;
        Minecraft mc = Minecraft.getInstance();
        boolean landing = !StanceController.diving && StanceController.landedTicks < 15 && StanceController.proneVirtual && CodArmorLink.state() != 5;
        if ((!StanceController.diving && !landing) || e.getEntity() != mc.player) return;
        float t = Math.min(1.0F, (StanceController.diveTicks + e.getPartialTick()) / 9.0F);
        float lean = StanceController.diving ? 40.0F + 50.0F * t : 90.0F;
        float yaw = Mth.lerp(e.getPartialTick(), mc.player.yRotO, mc.player.getYRot());
        var ps = e.getPoseStack();
        ps.pushPose();
        pushed = true;
        ps.translate(0.0, 0.35, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotationDegrees(lean));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(0.0, -0.35, 0.0);
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post e) {
        if (pushed) { e.getPoseStack().popPose(); pushed = false; }
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        int s = StanceController.shakeTicks;
        if (s <= 0) return;
        float k = s / 10.0F;
        double t = (Minecraft.getInstance().player != null ? Minecraft.getInstance().player.tickCount : 0) + e.getPartialTick();
        e.setRoll(e.getRoll() + (float) Math.sin(t * 2.1) * 2.2F * k);
        e.setPitch(e.getPitch() + (float) Math.cos(t * 2.7) * 1.6F * k);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && StanceController.shakeTicks > 0) StanceController.shakeTicks--;
    }
}
