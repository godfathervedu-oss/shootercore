package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Flat, big, touch friendly button with an amber accent bar. Not the vanilla look. */
public class FlatButton extends Button {
    private float hover = 0f;
    private final String hint;

    public FlatButton(int x, int y, int w, int h, Component label, String hint, OnPress press) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
        this.hint = hint;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        boolean over = this.active && this.isHoveredOrFocused();
        hover += ((over ? 1f : 0f) - hover) * 0.3f;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int bg = active ? Theme.lerpColor(Theme.PANEL, Theme.PANEL_HOVER, hover) : Theme.PANEL_DISABLED;
        g.fill(x, y, x + w, y + h, bg);
        int bar = 2 + (int) (hover * 4);
        g.fill(x, y, x + bar, y + h, active ? Theme.ACCENT : Theme.ACCENT_DIM);
        g.fill(x, y + h - 1, x + w, y + h, 0x33FFFFFF);
        Font font = Minecraft.getInstance().font;
        int color = active ? Theme.lerpColor(Theme.TEXT, Theme.ACCENT, hover) : Theme.TEXT_DIM;
        int ty = y + (h - 8) / 2;
        g.drawString(font, getMessage(), x + 12 + (int) (hover * 3), ty, color, false);
        if (hint != null && !hint.isEmpty()) {
            int hw = font.width(hint);
            g.drawString(font, hint, x + w - hw - 8, ty, active ? Theme.TEXT_DIM : 0xFF5A626D, false);
        }
    }
}
