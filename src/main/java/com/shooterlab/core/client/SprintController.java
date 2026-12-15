package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shift = sprint key. Hold (default) or click-to-toggle. Only Shift sprints may become tactical sprints. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class SprintController {
    private static boolean prev, toggled, intent;

    public static boolean shiftIntent() { return intent; }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { onTick0(e); } catch (Throwable ignored) { }
    }

    private static void onTick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) { prev = false; intent = false; return; }
        KeyMapping sprint = mc.options.keySprint;
        boolean physical = sprint.isDown();
        if (ClientConfig.SPRINT_TOGGLE.get()) {
            if (physical && !prev) toggled = !toggled;
            if (toggled && !mc.player.input.hasForwardImpulse()) toggled = false;
            if (toggled) sprint.setDown(true);
            intent = toggled;
        } else {
            toggled = false;
            intent = physical;
        }
        prev = physical;
    }
}
