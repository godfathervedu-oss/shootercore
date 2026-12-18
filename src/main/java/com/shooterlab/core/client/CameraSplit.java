package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** First and third person are separate camera systems: vanilla view bobbing (which also shakes the third person view) is off in third person only. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class CameraSplit {
    private static boolean swapped;

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        var o = Minecraft.getInstance().options;
        if (e.phase == TickEvent.Phase.START) {
            if (Minecraft.getInstance().player != null && !o.getCameraType().isFirstPerson() && o.bobView().get()) {
                o.bobView().set(false);
                swapped = true;
            }
        } else if (swapped) {
            o.bobView().set(true);
            swapped = false;
        }
    }
}
