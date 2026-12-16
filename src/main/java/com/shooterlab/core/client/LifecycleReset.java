package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Leaves nothing half-applied when you quit a world: movement state, camera state, synthetic key presses. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class LifecycleReset {
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        try { StanceController.reset(); } catch (Throwable ignored) { }
        try { AimCamera.reset(); } catch (Throwable ignored) { }
        try { ParachuteHolster.reset(); } catch (Throwable ignored) { }
        try { ParachuteView.restoreNow(); } catch (Throwable ignored) { }
        try {
            KeyMapping k = CodArmorLink.slideKey(); if (k != null) k.setDown(false);
            KeyMapping c = ParcoolLink.crawlKey(); if (c != null) c.setDown(false);
        } catch (Throwable ignored) { }
    }
}
