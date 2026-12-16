package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Short camera shake after a dolphin dive lands (the body animation itself is Epic Fight's). */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class DiveVisual {
    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        int s = StanceController.shakeTicks;
        if (s <= 0) return;
        float k = s / 10.0F;
        var p = Minecraft.getInstance().player;
        double t = (p != null ? p.tickCount : 0) + e.getPartialTick();
        e.setRoll(e.getRoll() + (float) Math.sin(t * 2.1) * 1.6F * k);
        e.setPitch(e.getPitch() + (float) Math.cos(t * 2.7) * 1.1F * k);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && StanceController.shakeTicks > 0) StanceController.shakeTicks--;
    }
}
