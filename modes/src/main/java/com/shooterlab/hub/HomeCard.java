package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Big banner card for the home menu: colored top bar, big title, small subtitle. */
public class HomeCard extends Button {
    private float hover;
    private final String sub;
    private final int color;

    public HomeCard(int x, int y, int w, int h, String title, String sub, int color, OnPress press) {
        super(x, y, w, h, Component.literal(title), press, DEFAULT_NARRATION);
        this.sub = sub;
        this.color = color;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        boolean over = active && isHoveredOrFocused();
        hover += ((over ? 1f : 0f) - hover) * 0.3f;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        g.fill(x, y, x + w, y + h, Theme.lerpColor(Theme.PANEL, Theme.PANEL_HOVER, hover));
        g.fillGradient(x, y, x + w, y + h, (color & 0x00FFFFFF) | 0x30000000, 0x00000000);
        g.fill(x, y, x + w, y + 3 + (int) (hover * 2), color);
        g.fill(x, y + h - 1, x + w, y + h, 0x33FFFFFF);
        Font f = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(x + 10, y + h / 2f - 12, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        g.drawString(f, getMessage(), 0, 0, Theme.lerpColor(Theme.TEXT, color, hover), false);
        g.pose().popPose();
        g.drawString(f, sub, x + 10, y + h / 2 + 8, Theme.TEXT_DIM, false);
    }
}
