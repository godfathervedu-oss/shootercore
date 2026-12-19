package com.shooterlab.core;

import com.mojang.brigadier.Command;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/**
 * Attachments are no longer put on guns by themselves (TaCZ Rooms' auto-reapply is switched off in the patched jar).
 * /recommended applies the remembered / recommended attachments of the gun in your hand, once. The Z menu button calls it.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID)
public class Recommended {
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("recommended").executes(c -> run(c.getSource())));
    }

    private static int run(CommandSourceStack src) {
        try {
            ServerPlayer p = src.getPlayerOrException();
            ItemStack gun = p.getMainHandItem();
            Class<?> gate = Class.forName("com.taczrooms.server.AttachGate");
            Class<?> presets = Class.forName("com.taczrooms.server.AttachmentPresets");
            Method apply = null;
            for (Method m : presets.getDeclaredMethods())
                if (m.getName().equals("applyPresetTo") && m.getParameterCount() == 2) apply = m;
            if (apply == null) { src.sendFailure(Component.literal("Recommended attachments are not available")); return 0; }
            apply.setAccessible(true);
            gate.getField("once").setBoolean(null, true);
            Object n;
            try { n = apply.invoke(null, p, gun); } finally { gate.getField("once").setBoolean(null, false); }
            int count = n instanceof Number num ? num.intValue() : 0;
            src.sendSuccess(() -> Component.literal(count > 0 ? "Recommended attachments applied (" + count + ")"
                    : "No recommended attachments saved for this gun yet: fit it once and it is remembered"), false);
            return Command.SINGLE_SUCCESS;
        } catch (Throwable t) {
            src.sendFailure(Component.literal("Recommended attachments failed: " + t.getClass().getSimpleName()));
            return 0;
        }
    }
}
