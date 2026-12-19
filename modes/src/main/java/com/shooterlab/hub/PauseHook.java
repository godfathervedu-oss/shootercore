package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Operator skin button on the pause menu (bottom left) so the skin can be changed inside a world. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public class PauseHook {
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen s)) return;
        try {
            event.addListener(new FlatButton(4, s.height - 26, 130, 22, Component.literal("OPERATOR SKIN"), "",
                    b -> Minecraft.getInstance().setScreen(new SkinSelectorScreen(s))));
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("pause button failed", t);
        }
    }
}
