package com.touchhud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** On / off, which controls to use, auto-hide, and the layout editor. */
final class MenuScreen extends Screen {
    MenuScreen() { super(Component.literal("Touch HUD")); }

    private void row(int i, String text, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> { run.run(); Layout.save(); rebuildWidgets(); })
                .bounds(width / 2 - 110, height / 2 - 70 + i * 24, 220, 20).build());
    }

    @Override
    protected void init() {
        row(0, "Touch HUD: " + (Layout.enabled ? "ON" : "OFF"), () -> Layout.enabled = !Layout.enabled);
        row(1, "Controls: " + (Layout.vanilla ? "LAUNCHER (vanilla)" : "TOUCH HUD"), () -> Layout.vanilla = !Layout.vanilla);
        row(2, "Hide when keyboard / mouse is used: " + (Layout.autoHide ? "ON" : "OFF"), () -> Layout.autoHide = !Layout.autoHide);
        addRenderableWidget(Button.builder(Component.literal("Edit layout"), b -> minecraft.setScreen(new EditScreen()))
                .bounds(width / 2 - 110, height / 2 + 30, 107, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset layout"), b -> { Layout.reset(); Layout.save(); })
                .bounds(width / 2 + 3, height / 2 + 30, 107, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 110, height / 2 + 56, 220, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, "Touch HUD", width / 2, height / 2 - 92, 0xFFFFFF);
        g.drawCenteredString(font, "Touching the screen brings the HUD back after a keyboard or mouse hid it.", width / 2, height / 2 - 82, 0xAAAAAA);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() { Layout.save(); super.onClose(); }
}
