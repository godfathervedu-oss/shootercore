package com.shooterlab.hub;

import com.shooterlab.hub.maps.MapFlow;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Quick match: you choose the MODE, the map is random, bots fill the teams. */
public class ModePickScreen extends Screen {
    private final Screen parent;

    public ModePickScreen(Screen parent) {
        super(Component.literal("MULTIPLAYER"));
        this.parent = parent;
    }

    private void go(String mode) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new QuickSetupScreen(this, mode));
    }

    @Override
    protected void init() {
        int cw = Math.min(250, width - 30);
        int ch = Math.max(34, Math.min(60, (height - 110) / 5));
        int gap = 8, x = width / 2 - cw / 2, y = 56;
        addRenderableWidget(new HomeCard(x, y, cw, ch, "TEAM DEATHMATCH", "Red vs Blue, first to 75 kills", Theme.ACCENT, b -> go("tdm")));
        y += ch + gap;
        addRenderableWidget(new HomeCard(x, y, cw, ch, "FREE FOR ALL", "Everyone against everyone, first to 30", 0xFFE5483B, b -> go("ffa")));
        y += ch + gap;
        addRenderableWidget(new HomeCard(x, y, cw, ch, "HARDPOINT", "Hold the rotating hill to score", 0xFF4DA3FF, b -> go("hardpoint")));
        y += ch + gap;
        addRenderableWidget(new HomeCard(x, y, cw, ch, "SEARCH & DESTROY", "Plant or defuse the bomb, one life", 0xFFB06AFF, b -> go("snd")));
        y += ch + gap;
        addRenderableWidget(new FlatButton(x, y, cw, 22, Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "MULTIPLAYER", 20, 18, Theme.ACCENT, false);
        g.drawString(font, "Pick a mode. A random map loads and the match starts with bots.", 20, 32, Theme.TEXT_DIM, false);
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
