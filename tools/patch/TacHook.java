package dev.spake404.epm.shooterpatch;

/** Added into SHOOTER_UNIFIED: makes a third person CodArmor tactical sprint count as ParCool's fast run for animation. */
public final class TacHook {
    private static Object call(Object o, Class<?> c, String name) throws Exception {
        return c.getMethod(name).invoke(o);
    }

    public static boolean active() {
        try {
            Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
            Object game = call(null, mc, "m_91087_");                                   // getInstance
            Object options = mc.getField("f_91066_").get(game);
            Object camera = options.getClass().getMethod("m_92176_").invoke(options);   // getCameraType
            if ((Boolean) camera.getClass().getMethod("m_90612_").invoke(camera)) return false;
            java.lang.reflect.Field tac = Class.forName("com.example.codarmormod.client.MovementController")
                    .getDeclaredField("tacSprinting");
            tac.setAccessible(true);
            return tac.getBoolean(null);
        } catch (Throwable t) { return false; }
    }

    public static void apply(Object event) {
        try {
            Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
            Object game = call(null, mc, "m_91087_");
            Object patch = event.getClass().getMethod("getPlayerPatch").invoke(event);
            if (patch.getClass().getMethod("getOriginal").invoke(patch) != mc.getField("f_91074_").get(game) || !active()) return;
            Object fastRun = Class.forName("com.yesman.epicparcool.ParcoolLivingMotions").getField("FAST_RUN").get(null);
            for (java.lang.reflect.Method m : event.getClass().getMethods())
                if (m.getName().equals("setMotion") && m.getParameterCount() == 1) { m.invoke(event, fastRun); return; }
        } catch (Throwable ignored) { }
    }
}
