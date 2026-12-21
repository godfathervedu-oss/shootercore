package com.shooterlab.hub.lobby;

import com.shooterlab.hub.FlatButton;
import com.shooterlab.hub.OfflineTest;
import com.shooterlab.hub.SkinNet;
import com.shooterlab.hub.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** CoD style class pick shown in the first seconds of a match countdown. */
public class LoadoutPickScreen extends Screen {
    private final List<String> classes;
    private int active;
    private final long deadline;

    LoadoutPickScreen(PickOpen m) {
        super(Component.literal("SELECT LOADOUT"));
        this.classes = m.classes();
        this.active = m.active();
        this.deadline = System.currentTimeMillis() + m.seconds() * 1000L;
    }

    static void open(PickOpen m) {
        ClassesSync.pushFromClient();
        Minecraft.getInstance().setScreen(new LoadoutPickScreen(m));
    }

    @Override
    protected void init() {
        int gap = 4;
        int bw = Math.min(190, (width - 30) / 2);
        int rows = (classes.size() + 1) / 2;
        int bh = Math.max(18, Math.min(30, (height - 90) / Math.max(1, rows) - gap));
        int x0 = width / 2 - bw - gap / 2, y0 = 40;
        for (int i = 0; i < classes.size(); i++) {
            String[] p = classes.get(i).split("\\|");
            String label = (i + 1) + "  " + (p.length > 1 ? p[1] : "") + " / " + (p.length > 2 ? p[2] : "");
            final int idx = i;
            addRenderableWidget(new FlatButton(x0 + (i % 2) * (bw + gap), y0 + (i / 2) * (bh + gap), bw, bh,
                    Component.literal(label), idx == active ? "ACTIVE" : "", b -> choose(idx)));
        }
        int by = y0 + rows * (bh + gap) + 4;
        addRenderableWidget(new FlatButton(x0, by, bw, 22, Component.literal("EDIT CLASSES"), "", b -> OfflineTest.openLoadout(this)));
        addRenderableWidget(new FlatButton(x0 + bw + gap, by, bw, 22, Component.literal("DEPLOY"), "", b -> onClose()));
    }

    private void choose(int idx) {
        active = idx;
        SkinNet.CHANNEL.sendToServer(new PickChoose(idx));
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() > deadline) onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xC0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        long left = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        g.drawString(font, "SELECT LOADOUT", 20, 14, Theme.ACCENT, false);
        g.drawString(font, "Match starts soon. Tap a class (it is also saved as your default). Closing in " + left + " s", 20, 27, Theme.TEXT_DIM, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
