package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class MenuButtons {
    private static boolean started = false;

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen s = event.getScreen();
        if (!started && s instanceof TitleScreen) {
            started = true;
            KeybindManager.startup();
            PerfPreset.applyOnce();
        }
        if (s instanceof OptionsScreen || s instanceof PauseScreen || s instanceof TitleScreen) {
            event.addListener(Button.builder(Component.literal("Shooter Settings"),
                    b -> Minecraft.getInstance().setScreen(new ShooterSettingsScreen(s))).bounds(4, 4, 110, 20).build());
            event.addListener(Button.builder(Component.literal("Mod Keybinds"),
                    b -> Minecraft.getInstance().setScreen(new KeybindsScreen(s, KeybindManager.Kind.ACTION))).bounds(4, 26, 110, 20).build());
            event.addListener(Button.builder(Component.literal("Mod Menu Options"),
                    b -> Minecraft.getInstance().setScreen(new MenuOptionsScreen(s))).bounds(4, 48, 110, 20).build());
        }
        String cn = s.getClass().getName();
        if (cn.endsWith("ShaderPackScreen") || cn.endsWith("SodiumOptionsGUI") || cn.endsWith("EmbeddiumOptionsGUI")) {
            event.addListener(Button.builder(Component.literal("Reload shaders"), b -> reloadShaders())
                    .bounds(4, s.height - 26, 110, 20).build());
        }
    }

    static void reloadShaders() {
        try {
            Method m = Class.forName("net.irisshaders.iris.Iris").getMethod("reload");
            m.invoke(null);
        } catch (Throwable t) {
            // Oculus not present or reload failed
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) KeybindManager.tickScheduled();
    }
}
