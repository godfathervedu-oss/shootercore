package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class MenuButtons {
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof OptionsScreen || event.getScreen() instanceof PauseScreen
                || event.getScreen() instanceof TitleScreen) {
            net.minecraft.client.gui.screens.Screen parent = event.getScreen();
            event.addListener(Button.builder(Component.literal("Shooter Settings"),
                    b -> parent.getMinecraft().setScreen(new ShooterSettingsScreen(parent)))
                    .bounds(4, 4, 100, 20).build());
        }
    }
}
