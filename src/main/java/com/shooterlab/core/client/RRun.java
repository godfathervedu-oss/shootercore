package com.shooterlab.core.client;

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

import java.lang.reflect.Method;
import java.util.ArrayList;

/**
 * Third-person tactical sprint = the R run. R itself is unbound (free for reload); while CodArmor's tactical sprint is active
 * in third person Shooter Core holds ParCool's FastRun key for you, so ParCool's FastRun action runs and Epic ParCool Momentum
 * plays its one-hand Natural Sprinter run. ParCool's own speed bonus is removed (CodArmor already provides the speed).
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class RRun {
    private static boolean active;
    private static Object previousControl;

    static boolean wanted() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.getCameraType().isFirstPerson() || CameraController.chuteFirst) return false;
        if (!ClientConfig.UNIFIED_EPIC.get() || !CodArmorLink.present() || !CodArmorLink.tacSprinting()) return false;
        return !StanceController.diving && !StanceController.proneVirtual && !ModeController.movementOwnsPose();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { tick0(e); } catch (Throwable ignored) { }
    }

    private static void tick0(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        KeyMapping key = ParcoolLink.fastRunKey();
        if (p == null || key == null) return;
        if (e.phase == TickEvent.Phase.START) {
            boolean want = mc.screen == null && wanted();
            if (want != active) {
                active = want;
                control(want);
                if (!want) key.setDown(false);
            }
            if (active) key.setDown(true);
        }
        if (active) strip(p);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void control(boolean on) {
        try {
            Object value = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client").getField("FastRunControl").get(null);
            Method get = value.getClass().getMethod("get");
            Method set = value.getClass().getMethod("set", Object.class);
            if (on) {
                previousControl = get.invoke(value);
                Class<Enum> type = (Class<Enum>) Class.forName("com.alrex.parcool.common.action.impl.FastRun$ControlType");
                set.invoke(value, Enum.valueOf(type, "PressKey"));
            } else if (previousControl != null) {
                set.invoke(value, previousControl);
            }
        } catch (Throwable ignored) { }
    }

    private static void strip(LocalPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        for (AttributeModifier m : new ArrayList<>(speed.getModifiers())) {
            if (m.getName().equals("parcool.modifier.fast_run")) speed.removeModifier(m.getId());
        }
    }

    static void reset() {
        try { KeyMapping k = ParcoolLink.fastRunKey(); if (k != null) k.setDown(false); control(false); } catch (Throwable ignored) { }
        active = false;
    }
}
