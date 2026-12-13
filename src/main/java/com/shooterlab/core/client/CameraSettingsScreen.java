package com.shooterlab.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Shoulder view offsets (stored in Shoulder Surfing's own config) and camera options. */
public class CameraSettingsScreen extends Screen {
    private final Screen parent;

    public CameraSettingsScreen(Screen parent) {
        super(Component.literal("Camera"));
        this.parent = parent;
    }

    private static Object cfg;
    private static Object value(String name) {
        try {
            if (cfg == null) cfg = Class.forName("com.github.exopandora.shouldersurfing.config.Config").getField("CLIENT").get(null);
            Field f = cfg.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(cfg);
        } catch (Throwable t) { return null; }
    }

    private void offsetSlider(int y, String label, String field, double min, double max) {
        Object v = value(field);
        if (v == null) return;
        try {
            Method get = v.getClass().getMethod("get");
            Method set = v.getClass().getMethod("set", Object.class);
            double cur = ((Number) get.invoke(v)).doubleValue();
            this.addRenderableWidget(new ForgeSlider(this.width / 2 - 100, y, 200, 20, Component.literal(label + ": "), Component.empty(),
                    min, max, cur, 0.05, 2, true) {
                @Override
                protected void applyValue() {
                    try { set.invoke(v, this.getValue()); } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        offsetSlider(40, "Shoulder offset X", "offsetX", -3.0, 3.0);
        offsetSlider(64, "Shoulder offset Y", "offsetY", -2.0, 2.0);
        offsetSlider(88, "Shoulder offset Z (distance)", "offsetZ", -8.0, 0.0);
        this.addRenderableWidget(Button.builder(Component.literal("Block default third person: " + (ClientConfig.BLOCK_DEFAULT_THIRD.get() ? "ON" : "OFF")), b -> {
            ClientConfig.BLOCK_DEFAULT_THIRD.set(!ClientConfig.BLOCK_DEFAULT_THIRD.get()); ClientConfig.SPEC.save(); this.rebuildWidgets();
        }).bounds(cx - 100, 116, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Third person while parachuting: " + (ClientConfig.CHUTE_THIRD_PERSON.get() ? "ON" : "OFF")), b -> {
            ClientConfig.CHUTE_THIRD_PERSON.set(!ClientConfig.CHUTE_THIRD_PERSON.get()); ClientConfig.SPEC.save(); this.rebuildWidgets();
        }).bounds(cx - 100, 140, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Epic Fight third-person animations: " + (ClientConfig.UNIFIED_EPIC.get() ? "ON" : "OFF")), b -> {
            ClientConfig.UNIFIED_EPIC.set(!ClientConfig.UNIFIED_EPIC.get()); ClientConfig.SPEC.save(); this.rebuildWidgets();
        }).bounds(cx - 100, 164, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Gun arms in 3rd person: " + (ClientConfig.GUN_VANILLA_ARMS.get() ? "First-to-Third" : "Epic Arsenal")), b -> {
            ClientConfig.GUN_VANILLA_ARMS.set(!ClientConfig.GUN_VANILLA_ARMS.get()); ClientConfig.SPEC.save(); this.rebuildWidgets();
        }).bounds(cx - 100, 188, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(cx - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() { this.minecraft.setScreen(parent); }
}
