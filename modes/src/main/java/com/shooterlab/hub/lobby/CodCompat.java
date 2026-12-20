package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Multiplayer rules for CodArmor (reflection, so nothing breaks if it is missing): no downed/revive, no parachute. */
public final class CodCompat {
    private static final String[] KNOCK = {"ENABLE_KNOCKOUT", "KNOCKOUT_ENABLED", "SELF_REVIVE_ENABLED"};
    private static final Map<String, Object> saved = new LinkedHashMap<>();
    private static boolean off;
    private static Method chute;
    private static boolean chuteLooked, chuteWarned;

    private CodCompat() {}

    public static void matchStart() {
        if (off) return;
        off = true;
        saved.clear();
        try {
            Class<?> cfg = Class.forName("com.example.codarmormod.Config");
            for (String name : KNOCK) {
                try {
                    Field f = cfg.getField(name);
                    Object cv = f.get(null);
                    Method get = cv.getClass().getMethod("get");
                    Method set = cv.getClass().getMethod("set", Object.class);
                    saved.put(name, get.invoke(cv));
                    set.invoke(cv, Boolean.FALSE);
                } catch (Throwable t) {
                    ShooterHub.LOGGER.warn("CodArmor option {} not changed: {}", name, t.toString());
                }
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("CodArmor not found, revive stays as is: {}", t.toString());
        }
    }

    public static void matchEnd() {
        if (!off) return;
        off = false;
        try {
            Class<?> cfg = Class.forName("com.example.codarmormod.Config");
            for (Map.Entry<String, Object> e : saved.entrySet()) {
                try {
                    Object cv = cfg.getField(e.getKey()).get(null);
                    cv.getClass().getMethod("set", Object.class).invoke(cv, e.getValue());
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        saved.clear();
    }

    /** Best effort: CodArmor MovementManager.stopChute, called for every living match player each tick. */
    public static void noChute(ServerPlayer p) {
        try {
            if (!chuteLooked) {
                chuteLooked = true;
                for (Method m : Class.forName("com.example.codarmormod.MovementManager").getDeclaredMethods()) {
                    if (m.getName().equals("stopChute") && java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1) {
                        m.setAccessible(true);
                        chute = m;
                    }
                }
            }
            if (chute == null) return;
            Class<?> t = chute.getParameterTypes()[0];
            if (t.isAssignableFrom(ServerPlayer.class)) chute.invoke(null, p);
            else if (t == UUID.class) chute.invoke(null, p.getUUID());
        } catch (Throwable t) {
            if (!chuteWarned) {
                chuteWarned = true;
                ShooterHub.LOGGER.warn("parachute block failed: {}", t.toString());
            }
            chute = null;
        }
    }
}
