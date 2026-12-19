package com.shooterlab.hub;

/** Colours and small helpers for the flat FPS look (ARGB ints). */
public final class Theme {
    private Theme() {}

    public static final int ACCENT = 0xFFFFB400;      // amber
    public static final int ACCENT_DIM = 0xFF8A6200;
    public static final int PANEL = 0xCC0B0E12;
    public static final int PANEL_HOVER = 0xE61A2028;
    public static final int PANEL_DISABLED = 0x99080A0D;
    public static final int TEXT = 0xFFE9EDF2;
    public static final int TEXT_DIM = 0xFF8C96A3;
    public static final int RED = 0xFFE5483B;

    public static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
