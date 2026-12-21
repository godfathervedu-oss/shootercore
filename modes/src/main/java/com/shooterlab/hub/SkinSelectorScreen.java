package com.shooterlab.hub;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Operator skin picker (CoD style): big preview on the left, card grid on the right. */
public class SkinSelectorScreen extends Screen {
    private static final String[] CATS = {"ALL", "CALL OF DUTY", "RESIDENT EVIL", "OPERATORS"};
    private static final String[] CAT_LABELS = {"ALL", "COD", "RE", "OPERATORS"};
    private static final int CW = 64, CH = 88, GAP = 4;

    private final Screen parent;
    private String cat = "ALL";
    private int page;
    private SkinEntry selected;
    private List<SkinEntry> shown = new ArrayList<>();
    private int gx, gy, cols = 1, rows = 1;
    private float time;
    private int flash;

    public SkinSelectorScreen(Screen parent) {
        super(Component.literal("OPERATOR SKIN"));
        this.parent = parent;
    }

    private void refresh() {
        shown = new ArrayList<>();
        for (SkinEntry e : SkinCatalog.all()) if (cat.equals("ALL") || e.category().equals(cat)) shown.add(e);
        int perPage = Math.max(1, cols * rows);
        int maxPage = Math.max(0, (shown.size() - 1) / perPage);
        page = Math.max(0, Math.min(page, maxPage));
    }

    @Override
    protected void init() {
        if (selected == null) {
            selected = SkinCatalog.byId(ClientSkins.selected());
            if (selected == null && !SkinCatalog.all().isEmpty()) selected = SkinCatalog.all().get(0);
        }
        int leftW = width * 2 / 5;
        int x0 = leftW + 12;
        gx = x0;
        gy = 54;
        cols = Math.max(1, (width - x0 - 10) / (CW + GAP));
        rows = Math.max(1, (height - gy - 36) / (CH + GAP));
        int tw = (width - x0 - 10) / CATS.length;
        for (int i = 0; i < CATS.length; i++) {
            final String c = CATS[i];
            addRenderableWidget(new FlatButton(x0 + i * tw, 28, tw - 3, 20, Component.literal(CAT_LABELS[i]), "", b -> {
                cat = c;
                page = 0;
                refresh();
            }));
        }
        int by = height - 28;
        addRenderableWidget(new FlatButton(x0, by, 70, 22, Component.literal("BACK"), "", b -> onClose()));
        addRenderableWidget(new FlatButton(x0 + 76, by, 40, 22, Component.literal("<"), "", b -> {
            page--;
            refresh();
        }));
        addRenderableWidget(new FlatButton(x0 + 120, by, 40, 22, Component.literal(">"), "", b -> {
            page++;
            refresh();
        }));
        int ew = Math.max(90, width - x0 - 10 - 166);
        addRenderableWidget(new FlatButton(x0 + 166, by, ew, 22, Component.literal("EQUIP"), "", b -> {
            if (selected != null) {
                ClientSkins.setSelected(selected.id());
                flash = 40;
            }
        }));
        addRenderableWidget(new FlatButton(12, height - 28, Math.max(120, leftW - 24), 22, Component.literal("USE ACCOUNT SKIN"), "", b -> {
            ClientSkins.setSelected(null);
            flash = 40;
        }));
        refresh();
    }

    @Override
    public void tick() {
        time += 1f;
        if (flash > 0) flash--;
    }

    private int perPage() {
        return Math.max(1, cols * rows);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        int leftW = width * 2 / 5;
        g.fill(0, 3, leftW, height, 0x66000000);
        g.drawString(font, "OPERATOR", 12, 12, Theme.ACCENT, false);
        g.drawString(font, "Choose your skin. Others in the match see it too.", 12, 24, Theme.TEXT_DIM, false);
        if (selected != null) {
            float scale = Math.max(3f, Math.min(7f, (height - 120) / 32f));
            int cx = leftW / 2;
            int top = Math.max(44, (int) ((height - 32 * scale) / 2) - 4);
            SkinCard.renderBig(g, SkinCatalog.texture(selected.id()), selected.slim(), cx, top, scale, time + pt);
            g.drawCenteredString(font, selected.name(), cx, (int) (top + 32 * scale + 6), Theme.TEXT);
            boolean eq = selected.id().equals(ClientSkins.selected());
            g.drawCenteredString(font, eq ? "EQUIPPED" : selected.category(), cx, (int) (top + 32 * scale + 18), eq ? Theme.ACCENT : Theme.TEXT_DIM);
        }
        if (flash > 0) g.drawString(font, "SAVED", width - 50, 12, Theme.ACCENT, false);
        // cards
        int start = page * perPage();
        for (int i = 0; i < perPage() && start + i < shown.size(); i++) {
            SkinEntry e = shown.get(start + i);
            int x = gx + (i % cols) * (CW + GAP);
            int y = gy + (i / cols) * (CH + GAP);
            boolean over = mx >= x && mx < x + CW && my >= y && my < y + CH;
            boolean sel = e == selected;
            g.fill(x, y, x + CW, y + CH, over ? Theme.PANEL_HOVER : Theme.PANEL);
            if (sel) {
                g.fill(x, y, x + CW, y + 2, Theme.ACCENT);
                g.fill(x, y + CH - 2, x + CW, y + CH, Theme.ACCENT);
            }
            SkinCard.render(g, SkinCatalog.texture(e.id()), e.slim(), x + CW / 2, y + 6, 2f, 0f);
            String label = font.plainSubstrByWidth(e.name(), CW - 4);
            g.drawCenteredString(font, label, x + CW / 2, y + CH - 14, sel ? Theme.ACCENT : Theme.TEXT);
            if (e.id().equals(ClientSkins.selected())) g.drawString(font, "E", x + 3, y + 3, Theme.ACCENT, false);
        }
        int pages = Math.max(1, (shown.size() + perPage() - 1) / perPage());
        g.drawString(font, (page + 1) + "/" + pages, gx + 250 > width - 40 ? gx : gx + 0, height - 40, Theme.TEXT_DIM, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int start = page * perPage();
        for (int i = 0; i < perPage() && start + i < shown.size(); i++) {
            int x = gx + (i % cols) * (CW + GAP);
            int y = gy + (i / cols) * (CH + GAP);
            if (mx >= x && mx < x + CW && my >= y && my < y + CH) {
                selected = shown.get(start + i);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        page += delta < 0 ? 1 : -1;
        refresh();
        return true;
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
