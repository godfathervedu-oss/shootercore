package com.example.codarmormod.shooterpatch;

/** Added into CodArmor: its model tilt, camera roll and FOV code only runs in first person (and for the parachute). */
public final class CodGuard {
    public static boolean skip(Object event) {
        try {
            Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
            Object game = mc.getMethod("m_91087_").invoke(null);
            Object options = mc.getField("f_91066_").get(game);
            Object camera = options.getClass().getMethod("m_92176_").invoke(options);
            if ((Boolean) camera.getClass().getMethod("m_90612_").invoke(camera)) return false;
            java.lang.reflect.Field st = Class.forName("com.example.codarmormod.client.MovementController").getDeclaredField("localState");
            st.setAccessible(true);
            int state = st.getInt(null);
            if (state == 7 || state == 8) return false;                                  // parachute keeps CodArmor's look
            if (event.getClass().getName().contains("RenderPlayerEvent"))
                return event.getClass().getMethod("getEntity").invoke(event) == mc.getField("f_91074_").get(game);
            return true;
        } catch (Throwable t) { return false; }
    }
}
