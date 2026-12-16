package com.touchhud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag a button to move it; the row in the middle resizes / hides the selected one. */
final class EditScreen extends Screen {
    private Layout.B selected;
    private boolean dragging;

    EditScreen() { super(Component.literal("Touch HUD layout")); }

    private void add(int i, String text, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> run.run())
                .bounds(width / 2 - 140 + (i % 4) * 70, height / 2 - 22 + (i / 4) * 24, 68, 20).build());
    }

    @Override
    protected void init() {
        add(0, "Smaller", () -> { if (selected != null) selected.r = Math.max(.025F, selected.r - .008F); });
        add(1, "Bigger", () -> { if (selected != null) selected.r = Math.min(.25F, selected.r + .008F); });
        add(2, "Hide/Show", () -> { if (selected != null && !selected.id.equals("edit")) selected.hidden = !selected.hidden; });
        add(3, "Opacity", () -> Layout.alpha = Layout.alpha >= 0.95F ? 0.2F : Layout.alpha + 0.15F);
        add(4, "Look -", () -> Layout.sens = Math.max(.2F, Layout.sens - .1F));
        add(5, "Look +", () -> Layout.sens = Math.min(4F, Layout.sens + .1F));
        add(6, "Reset all", Layout::reset);
        add(7, "Save", this::onClose);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        for (Layout.B b : Layout.ALL) {
            Hud.draw(g, b, b == selected, width, height);
            if (b.hidden) g.drawCenteredString(font, "(off)", (int) (b.x * width), (int) (b.y * height) + 6, 0xFF7777);
        }
        g.drawCenteredString(font, String.format("Drag to move. Look speed %.1f", Layout.sens), width / 2, height / 2 - 36, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (Layout.B b : Layout.ALL)
            if (Math.hypot(mx - b.x * width, my - b.y * height) <= b.r * height) { selected = b; dragging = true; }
        return dragging;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging || selected == null) return super.mouseDragged(mx, my, button, dx, dy);
        selected.x = (float) Math.max(0, Math.min(1, mx / width));
        selected.y = (float) Math.max(0, Math.min(1, my / height));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void onClose() {
        Layout.save();
        super.onClose();
    }
}
