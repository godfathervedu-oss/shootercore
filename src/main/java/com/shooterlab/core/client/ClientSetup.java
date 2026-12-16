package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** One place for everything that must run after all mods are loaded (reflection hooks into other mods). */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            run("aim offset", AimCamera::setup);
            run("fov", FovHandler::setup);
            run("gun styles", GunStyleMap::setup);
        });
    }

    private static void run(String what, Runnable r) {
        try { r.run(); } catch (Throwable t) { ShooterCore.LOGGER.warn("Shooter Core setup step '{}' failed: {}", what, t.toString()); }
    }
}
