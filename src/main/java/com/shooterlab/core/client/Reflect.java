package com.shooterlab.core.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Reflection helpers so Shooter Core needs no compile-time dependency on other mods. */
public class Reflect {
    public static Field field(String cls, String name) {
        try {
            Field f = Class.forName(cls).getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    public static Method method(String cls, String name, Class<?>... params) {
        try {
            Method m = Class.forName(cls).getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }

    public static int getInt(Field f, int def) {
        try { return f == null ? def : f.getInt(null); } catch (Throwable t) { return def; }
    }

    public static boolean getBool(Field f, boolean def) {
        try { return f == null ? def : f.getBoolean(null); } catch (Throwable t) { return def; }
    }

    public static void setBool(Field f, boolean v) {
        try { if (f != null) f.setBoolean(null, v); } catch (Throwable ignored) { }
    }

    public static Object getObj(Field f) {
        try { return f == null ? null : f.get(null); } catch (Throwable t) { return null; }
    }
}
