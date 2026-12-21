package com.shooterlab.hub.br;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Plane instead of the dragon, and no floating bodies of the players riding inside it. */
public final class CarrierClient {
    private CarrierClient() {}

    @Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent
        public static void onRegister(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(EntityType.ENDER_DRAGON, PlaneRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
    public static final class Riders {
        @SubscribeEvent
        public static void onPlayer(RenderPlayerEvent.Pre e) {
            if (e.getEntity().getVehicle() instanceof EnderDragon d && PlaneRenderer.isCarrier(d)) e.setCanceled(true);
        }
    }
}
