package com.shooterlab.hub;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Simple message screen in the hub style. */
public class InfoScreen extends Screen {
    private final Screen parent;
    private final String heading;
    private final List<String> lines;

    public InfoScreen(Screen parent, String heading, List<String> lines) {
        super(Component.literal(heading));
        this.parent = parent;
        this.heading = heading;
        this.lines = lines;
    }

    @Override
    protected void init() {
        int w = Math.min(200, width - 20);
        addRenderableWidget(new FlatButton(width / 2 - w / 2, height - 40, w, 24, Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, heading, 20, 20, Theme.ACCENT, false);
        int y = 44;
        for (String l : lines) {
            g.drawString(font, l, 20, y, Theme.TEXT, false);
            y += 12;
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
