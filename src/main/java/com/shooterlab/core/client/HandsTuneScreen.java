package com.shooterlab.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;
import net.minecraftforge.common.ForgeConfigSpec;

/** Sliders to tune where the first-person parachute hands appear. */
public class HandsTuneScreen extends Screen {
    private final Screen parent;

    public HandsTuneScreen(Screen parent) {
        super(Component.literal("Parachute hands"));
        this.parent = parent;
    }

    private void slider(int y, String label, ForgeConfigSpec.IntValue v, int min, int max) {
        this.addRenderableWidget(new ForgeSlider(this.width / 2 - 100, y, 200, 20, Component.literal(label + ": "), Component.empty(),
                min, max, v.get(), 1, 0, true) {
            @Override
            protected void applyValue() {
                v.set((int) Math.round(this.getValue()));
                ClientConfig.SPEC.save();
            }
        });
    }

    @Override
    protected void init() {
        slider(40, "Height", ClientConfig.HAND_HEIGHT, -150, 100);
        slider(64, "Spread", ClientConfig.HAND_SPREAD, -50, 100);
        slider(112, "Distance", ClientConfig.HAND_DEPTH, 30, 200);
        slider(88, "Lean", ClientConfig.HAND_TILT, -60, 60);
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        g.drawCenteredString(this.font, "Jump from height, open parachute, then adjust here", this.width / 2, 26, 0xAAAAAA);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() { this.minecraft.setScreen(parent); }
}
