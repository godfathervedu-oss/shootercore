package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

/** Multiplayer entry. Quick Play, Private Match and Friends are placeholders until phases P2/P3 (see modes/PLAN.md). */
public class MultiplayerHubScreen extends Screen {
    private final Screen parent;

    public MultiplayerHubScreen(Screen parent) {
        super(Component.literal("MULTIPLAYER"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int bw = Math.min(230, width - 30);
        int bh = 24, gap = 5;
        int total = 6 * (bh + gap);
        int x = width / 2 - bw / 2;
        int y = Math.max(60, (height - total) / 2 + 14);
        FlatButton quick = new FlatButton(x, y, bw, bh, Component.literal("QUICK PLAY"), "SOON", b -> {});
        quick.active = false;
        addRenderableWidget(quick);
        y += bh + gap;
        FlatButton priv = new FlatButton(x, y, bw, bh, Component.literal("PRIVATE MATCH"), "SOON", b -> {});
        priv.active = false;
        addRenderableWidget(priv);
        y += bh + gap;
        FlatButton friends = new FlatButton(x, y, bw, bh, Component.literal("FRIENDS"), "SOON", b -> {});
        friends.active = false;
        addRenderableWidget(friends);
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("SERVER LIST"), ">",
                b -> Minecraft.getInstance().setScreen(new JoinMultiplayerScreen(this))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("HOST A WORLD"), ">",
                b -> Minecraft.getInstance().setScreen(new SelectWorldScreen(this))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "MULTIPLAYER", 20, 18, Theme.ACCENT, false);
        g.drawString(font, "Open a world to LAN from the pause menu, then friends join from Server List.", 20, 32, Theme.TEXT_DIM, false);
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
