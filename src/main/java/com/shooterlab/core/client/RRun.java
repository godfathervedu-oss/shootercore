package com.shooterlab.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;

/**
 * Third person tactical sprint shows the "R run": Shooter Core holds ParCool's Fast Run key for you, so Epic ParCool
 * Momentum picks its own weapon run animation. ParCool's extra speed is removed again, so only the animation changes.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class RRun {
    private static KeyMapping key;
    private static boolean searched, active;
    private static Object previousControl;

    static boolean wanted() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.getCameraType().isFirstPerson() && CodArmorLink.present()
                && CodArmorLink.tacSprinting() && !StanceController.diving && !StanceController.sliding;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (!searched) {
            searched = true;
            for (KeyMapping km : mc.options.keyMappings) {
                String n = km.getName();
                if (n.equals("key.parcool.FastRun")) key = km;
                // Shift drives fast run, Shooter Core drives the Epic Fight mode: neither needs a key
                if (n.equals("key.parcool.FastRun") || (n.equals("key.epicfight.switch_mode") && ClientConfig.UNIFIED_EPIC.get()))
                    km.setKey(InputConstants.UNKNOWN);
            }
            KeyMapping.resetMapping();
        }
        if (key == null) return;
        boolean want = mc.screen == null && wanted();
        if (e.phase == TickEvent.Phase.START) {
            if (want != active) {
                active = want;
                control(want);
                if (!want) key.setDown(false);
            }
            if (active) key.setDown(true);
        }
        if (active) stripSpeed(p);
    }

    /** ParCool must be in "hold the key" mode while we hold it; the person's own setting comes back afterwards */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void control(boolean on) {
        try {
            Object value = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client").getField("FastRunControl").get(null);
            var get = value.getClass().getMethod("get");
            var set = value.getClass().getMethod("set", Object.class);
            get.setAccessible(true);
            set.setAccessible(true);
            if (on) {
                previousControl = get.invoke(value);
                Class<Enum> type = (Class<Enum>) Class.forName("com.alrex.parcool.common.action.impl.FastRun$ControlType");
                set.invoke(value, Enum.valueOf(type, "PressKey"));
            } else if (previousControl != null) {
                set.invoke(value, previousControl);
            }
        } catch (Throwable ignored) { }
    }

    private static void stripSpeed(LocalPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        for (AttributeModifier m : new ArrayList<>(speed.getModifiers()))
            if (m.getName().equals("parcool.modifier.fast_run")) speed.removeModifier(m.getId());
    }
}
