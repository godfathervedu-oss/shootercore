package com.shooterlab.core.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;

import java.util.List;

public class ShooterSettingsScreen extends Screen {
    private final Screen parent;
    private int conflictCount = 0;

    public ShooterSettingsScreen(Screen parent) {
        super(Component.literal("Shooter Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        this.addRenderableWidget(new ForgeSlider(cx - 100, 30, 200, 20,
                Component.literal("Third-person FOV: "), Component.empty(),
                30, 110, ClientConfig.THIRD_PERSON_FOV.get(), 1, 0, true) {
            @Override
            protected void applyValue() {
                ClientConfig.THIRD_PERSON_FOV.set((int) Math.round(this.getValue()));
                ClientConfig.SPEC.save();
            }
        });
        this.addRenderableWidget(Button.builder(Component.literal("Tactical sprint: " + (ClientConfig.SPRINT_TOGGLE.get() ? "click Shift to toggle" : "hold Shift")), b -> {
            ClientConfig.SPRINT_TOGGLE.set(!ClientConfig.SPRINT_TOGGLE.get());
            ClientConfig.SPEC.save();
            this.rebuildWidgets();
        }).bounds(cx - 100, 54, 200, 20).build());
        this.addRenderableWidget(new ForgeSlider(cx - 100, 78, 200, 20,
                Component.literal("C hold time: "), Component.literal(" ticks"),
                3, 30, ClientConfig.HOLD_TICKS.get(), 1, 0, true) {
            @Override
            protected void applyValue() {
                ClientConfig.HOLD_TICKS.set((int) Math.round(this.getValue()));
                ClientConfig.SPEC.save();
            }
        });
        this.addRenderableWidget(Button.builder(Component.literal(Profiler.isRunning() ? "Profiling... (20 s)" : "Run FPS profile (20 s)"), b -> {
            Profiler.start(20);
            b.active = false;
        }).bounds(cx - 100, 102, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Camera / shoulder offsets / Epic Fight animations..."),
                b -> this.minecraft.setScreen(new CameraSettingsScreen(this))).bounds(cx - 100, 126, 200, 20).build());
        List<List<KeyMapping>> groups = KeybindDoctor.conflicts();
        conflictCount = groups.size();
        int y = 174;
        int shown = 0;
        for (List<KeyMapping> g : groups) {
            if (shown >= 8 || y > this.height - 50) break;
            int n = Math.min(g.size(), 3);
            int w = 130;
            int x = cx - (n * (w + 4)) / 2;
            for (int i = 0; i < n; i++) {
                final KeyMapping km = g.get(i);
                String label = Component.translatable(km.getName()).getString();
                if (label.length() > 20) label = label.substring(0, 20);
                this.addRenderableWidget(Button.builder(Component.literal("x " + label), b -> {
                    KeybindDoctor.unbind(km);
                    this.rebuildWidgets();
                }).bounds(x + i * (w + 4), y, w, 20).build());
            }
            y += 24;
            shown++;
        }
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(cx - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        g.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        g.drawCenteredString(this.font, conflictCount == 0 ? "No key conflicts" :
                "Key conflicts: " + conflictCount + " (click an action to unbind it from the shared key)",
                this.width / 2, 152, conflictCount == 0 ? 0x55FF55 : 0xFFAA00);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
