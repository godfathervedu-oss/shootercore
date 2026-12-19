package com.shooterlab.hub.zone;

/** Shared by server and client so both compute the same circle. */
public final class ZoneMath {
    private ZoneMath() {}

    /** Ease in and out: the circle starts slowly, moves faster in the middle, settles at the end (not constant speed). */
    public static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
