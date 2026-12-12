package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class KeybindDoctor {
    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(KeybindDoctor::writeReport);
    }

    static void writeReport() {
        Minecraft mc = Minecraft.getInstance();
        Map<String, List<KeyMapping>> groups = new TreeMap<>();
        for (KeyMapping km : mc.options.keyMappings) {
            groups.computeIfAbsent(km.getKey().getName() + " + " + km.getKeyModifier(), k -> new ArrayList<>()).add(km);
        }
        StringBuilder sb = new StringBuilder("# Shooter Core keybind report\n\n## CONFLICTS\n");
        for (Map.Entry<String, List<KeyMapping>> e : groups.entrySet()) {
            if (e.getValue().size() > 1 && !e.getKey().startsWith("key.keyboard.unknown")) {
                sb.append(e.getKey()).append(" ->");
                for (KeyMapping km : e.getValue()) sb.append(" [").append(km.getName()).append("]");
                sb.append('\n');
            }
        }
        sb.append("\n## ALL\n");
        for (KeyMapping km : mc.options.keyMappings) {
            sb.append(km.getCategory()).append(" | ").append(km.getName()).append(" | ")
              .append(km.getKey().getName()).append(" | ").append(km.getKeyModifier()).append('\n');
        }
        try {
            Path out = mc.gameDirectory.toPath().resolve("shootercore-keybinds.txt");
            Files.writeString(out, sb.toString());
        } catch (IOException ignored) { }
    }
}
