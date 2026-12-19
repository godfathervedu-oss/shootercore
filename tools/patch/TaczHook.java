package com.tacz.guns.client.shooterhook;

import java.lang.reflect.Method;

/** Added into TaCZ: the two things Double Time's TaCZ mixins did, answered by Shooter Core's TacSprint. */
public final class Hook {
    private static Method free, sprint;
    private static boolean looked;

    private static void look() {
        looked = true;
        try {
            Class<?> c = Class.forName("com.shooterlab.core.client.TacSprint");
            free = c.getDeclaredMethod("leftHandFree");
            sprint = c.getDeclaredMethod("taczSprinting", Object.class);
            free.setAccessible(true);
            sprint.setAccessible(true);
        } catch (Throwable ignored) { }
    }

    /** the gun's own left hand is not drawn while the support arm is freed */
    public static boolean leftHandFree() {
        if (!looked) look();
        try { return free != null && (Boolean) free.invoke(null); } catch (Throwable t) { return false; }
    }

    /** what TaCZ's run animation sees as "sprinting": false during the tactical sprint, so no run pose under the high ready */
    public static boolean sprinting(Object player) {
        if (!looked) look();
        try {
            if (sprint != null) return (Boolean) sprint.invoke(null, player);
            return (Boolean) player.getClass().getMethod("m_20142_").invoke(player);
        } catch (Throwable t) { return false; }
    }
}
