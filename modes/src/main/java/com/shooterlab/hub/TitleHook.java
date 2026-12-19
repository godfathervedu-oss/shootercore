package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Adds the SHOOTER PACK button to the Minecraft title screen. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public class TitleHook {
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen s)) return;
        try {
            int j = s.height / 4 + 48;
            int y = Math.max(78, j - 26);
            int w = Math.min(220, s.width - 20);
            event.addListener(new FlatButton(s.width / 2 - w / 2, y, w, 20, Component.literal("SHOOTER PACK"), "PLAY",
                    b -> Minecraft.getInstance().setScreen(new HubScreen(s))));
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("title button failed", t);
        }
    }
}
