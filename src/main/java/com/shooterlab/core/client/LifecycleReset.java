package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Leaves nothing half-applied when you quit a world: movement state, camera offsets, synthetic key presses. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class LifecycleReset {
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        try { StanceController.reset(); } catch (Throwable ignored) { }
        try { CameraController.reset(); } catch (Throwable ignored) { }
        try { ParachuteHolster.reset(); } catch (Throwable ignored) { }
        try { RRun.reset(); } catch (Throwable ignored) { }
        try { var k = CodArmorLink.slideKey(); if (k != null) k.setDown(false); } catch (Throwable ignored) { }
    }
}
