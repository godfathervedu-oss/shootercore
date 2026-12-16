package com.shooterlab.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/** Epic Fight access through reflection (no compile-time dependency). */
public class EpicLink {
    private static boolean init, ok;
    private static Method getPatch, isEpic, toEpic, toVanilla;
    private static Class<?> playerPatchClass;

    private static void init() {
        if (init) return;
        init = true;
        try {
            Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            getPatch = caps.getMethod("getEntityPatch", Entity.class, Class.class);
            playerPatchClass = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
            isEpic = playerPatchClass.getMethod("isEpicFightMode");
            toEpic = playerPatchClass.getMethod("toEpicFightMode", boolean.class);
            toVanilla = playerPatchClass.getMethod("toVanillaMode", boolean.class);
            ok = true;
        } catch (Throwable t) { ok = false; }
    }

    public static boolean present() { init(); return ok; }

    private static Object patch() {
        init();
        if (!ok) return null;
        try { return getPatch.invoke(null, Minecraft.getInstance().player, playerPatchClass); } catch (Throwable t) { return null; }
    }

    public static boolean isEpic() {
        Object p = patch();
        if (p == null) return false;
        try { return (Boolean) isEpic.invoke(p); } catch (Throwable t) { return false; }
    }

    public static void setEpic(boolean epic) {
        Object p = patch();
        if (p == null) return;
        var options = Minecraft.getInstance().options;
        var view = options.getCameraType();
        try { (epic ? toEpic : toVanilla).invoke(p, false); } catch (Throwable ignored) { }
        if (options.getCameraType() != view) options.setCameraType(view);
    }
}
