package com.shooterlab.core.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Read / write Shoulder Surfing's camera offsets (its own config values). */
public class SsrOffsets {
    private static Object cfg;

    private static Object value(String name) {
        try {
            if (cfg == null) cfg = Class.forName("com.github.exopandora.shouldersurfing.config.Config").getField("CLIENT").get(null);
            Field f = cfg.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(cfg);
        } catch (Throwable t) { return null; }
    }

    public static double get(String name) {
        try { Object v = value(name); return ((Number) v.getClass().getMethod("get").invoke(v)).doubleValue(); } catch (Throwable t) { return 0.0; }
    }

    public static void set(String name, double d) {
        try { Object v = value(name); Method m = v.getClass().getMethod("set", Object.class); m.invoke(v, d); } catch (Throwable ignored) { }
    }
}
