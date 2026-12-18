package com.shooterlab.core.client;

import net.minecraft.client.KeyMapping;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Access to CodArmor's movement controller (slide / prone / tactical sprint / parachute). */
public class CodArmorLink {
    static final String MC = "com.example.codarmormod.client.MovementController";
    static final String KB = "com.example.codarmormod.client.KeyBindingRegistry";
    static Field localState = Reflect.field(MC, "localState");
    static Field tacSprinting = Reflect.field(MC, "tacSprinting");
    static Field tacNeedsReset = Reflect.field(MC, "tacNeedsReset");
    static Field tacEnergy = Reflect.field(MC, "tacEnergy");
    static java.lang.reflect.Method startM = method("startTacSprint"), stopM = method("stopTacSprint");

    private static java.lang.reflect.Method method(String name) {
        try {
            var m = Class.forName(MC).getDeclaredMethod(name, net.minecraft.client.player.LocalPlayer.class);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) { return null; }
    }

    public static void setEnergy(float v) {
        try { if (tacEnergy != null) tacEnergy.setFloat(null, v); } catch (Throwable ignored) { }
    }

    public static float energy() {
        try { return tacEnergy == null ? 0F : tacEnergy.getFloat(null); } catch (Throwable t) { return 0F; }
    }

    /** Shooter Core is now the only thing that starts a tactical sprint; CodArmor's own trigger is patched out */
    public static void startTac(net.minecraft.client.player.LocalPlayer p) {
        try { if (startM != null) startM.invoke(null, p); } catch (Throwable ignored) { }
    }

    public static void stopTac(net.minecraft.client.player.LocalPlayer p) {
        try { if (stopM != null) stopM.invoke(null, p); } catch (Throwable ignored) { }
    }

    static Field slideKey = Reflect.field(KB, "SLIDE_KEY");

    public static boolean present() { return localState != null && slideKey != null; }

    public static int state() { return Reflect.getInt(localState, 0); }
    public static boolean tacSprinting() { return Reflect.getBool(tacSprinting, false); }
    public static void blockTacSprint() { Reflect.setBool(tacNeedsReset, true); }

    public static KeyMapping slideKey() {
        Object o = Reflect.getObj(slideKey);
        return o instanceof KeyMapping ? (KeyMapping) o : null;
    }
}
