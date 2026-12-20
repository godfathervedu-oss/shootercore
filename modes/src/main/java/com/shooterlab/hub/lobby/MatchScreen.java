package com.shooterlab.hub.lobby;

import com.shooterlab.hub.FlatButton;
import com.shooterlab.hub.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-world MATCH menu (pause menu button): touch friendly buttons that send the /match commands. */
public class MatchScreen extends Screen {
    private final Screen parent;

    public MatchScreen(Screen parent) {
        super(Component.literal("MATCH"));
        this.parent = parent;
    }

    private void cmd(String c, boolean close) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand(c);
        if (close) mc.setScreen(null);
    }

    private int bx, by, bw, col;
    private static final int BH = 24, GAP = 5;

    private void add(String label, String hint, String command, boolean close) {
        int x = bx + (col % 2) * (bw + GAP);
        int y = by + (col / 2) * (BH + GAP);
        addRenderableWidget(new FlatButton(x, y, bw, BH, Component.literal(label), hint, b -> cmd(command, close)));
        col++;
    }

    @Override
    protected void init() {
        col = 0;
        bw = Math.min(150, (width - 40) / 2);
        bx = width / 2 - bw - GAP / 2;
        by = 52;
        add("JOIN LOBBY", "", "match join", true);
        add("LEAVE LOBBY", "", "match leave", true);
        add("STATUS", "", "match status", true);
        add("LOADOUT", "L", "mwloadout", true);
        add("LOBBY ON", "OP", "match on", true);
        add("LOBBY OFF", "OP", "match off", true);
        add("START NOW", "OP", "match start", true);
        add("STOP MATCH", "OP", "match stop", true);
        add("MODE: TDM", "OP", "match mode tdm", true);
        add("MODE: FFA", "OP", "match mode ffa", true);
        add("MODE: HARDPOINT", "OP", "match mode hardpoint", true);
        addRenderableWidget(new FlatButton(bx + (col % 2) * (bw + GAP), by + (col / 2) * (BH + GAP), bw, BH,
                Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xE0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "MATCH", 20, 16, Theme.ACCENT, false);
        g.drawString(font, "Join the lobby; the match starts by itself when enough players are in.", 20, 30, Theme.TEXT_DIM, false);
        g.drawString(font, "OP buttons need operator rights (host of a LAN world is op).", 20, 40, Theme.TEXT_DIM, false);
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
