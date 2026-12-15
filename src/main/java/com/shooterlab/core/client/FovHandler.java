package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class FovHandler {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson()) return;
        double vanilla = mc.options.fov().get();
        if (vanilla <= 0) return;
        double m = event.getFOV() / vanilla;                       // speed / sprint modifiers
        double kept = 1.0 + (m - 1.0) * (ClientConfig.SPRINT_FOV_SCALE.get() / 100.0);
        event.setFOV(ClientConfig.THIRD_PERSON_FOV.get() * kept);
    }
}
