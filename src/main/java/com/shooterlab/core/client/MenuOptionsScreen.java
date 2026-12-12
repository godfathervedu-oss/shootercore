package com.shooterlab.core.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** "Mod Menu Options": menus of all mods. Deselected ones (no key) first, selected ones after. */
public class MenuOptionsScreen extends Screen {
    private final Screen parent;
    private OptList list;

    public MenuOptionsScreen(Screen parent) {
        super(Component.literal("Mod Menu Options"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        list = new OptList(this.minecraft, this.width, this.height, 36, this.height - 34);
        List<KeyMapping> off = new ArrayList<>(), on = new ArrayList<>();
        for (KeyMapping km : KeybindManager.all(KeybindManager.Kind.MENU)) {
            if (KeybindManager.isDeselected(km) || km.isUnbound()) off.add(km); else on.add(km);
        }
        for (KeyMapping km : off) list.add(new Row(km, false));
        for (KeyMapping km : on) list.add(new Row(km, true));
        this.addWidget(list);
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        list.render(g, mx, my, pt);
        g.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFF);
        g.drawCenteredString(this.font, "Deselected menus on top (open them here), keys-on below", this.width / 2, 22, 0xAAAAAA);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() { this.minecraft.setScreen(parent); }

    class OptList extends ContainerObjectSelectionList<Row> {
        OptList(Minecraft mc, int w, int h, int top, int bottom) { super(mc, w, h, top, bottom, 24); }
        void add(Row r) { this.addEntry(r); }
        @Override public int getRowWidth() { return 330; }
        @Override protected int getScrollbarPosition() { return this.width / 2 + 170; }
    }

    class Row extends ContainerObjectSelectionList.Entry<Row> {
        final KeyMapping km;
        final boolean selected;
        final Button open, toggle;
        final List<AbstractWidget> kids = new ArrayList<>();

        Row(KeyMapping km, boolean selected) {
            this.km = km;
            this.selected = selected;
            open = Button.builder(Component.literal("Open"), b -> KeybindManager.openMenu(km)).bounds(0, 0, 50, 20).build();
            toggle = Button.builder(Component.literal(selected ? "Deselect" : "Select"), b -> {
                if (selected) KeybindManager.deselect(km); else KeybindManager.reselect(km);
                MenuOptionsScreen.this.rebuildWidgets();
            }).bounds(0, 0, 62, 20).build();
            kids.add(open);
            kids.add(toggle);
        }

        @Override
        public void render(GuiGraphics g, int idx, int top, int left, int width, int height, int mx, int my, boolean hov, float pt) {
            String name = Component.translatable(km.getName()).getString();
            if (name.length() > 36) name = name.substring(0, 36);
            g.drawString(font, name, left, top + 6, selected ? 0xFFFFFF : 0xFFCC55);
            String key = km.isUnbound() ? "-" : km.getTranslatedKeyMessage().getString();
            g.drawString(font, key, left + width - 130 - font.width(key), top + 6, 0x888888);
            open.setX(left + width - 120); open.setY(top); open.render(g, mx, my, pt);
            toggle.setX(left + width - 66); toggle.setY(top); toggle.render(g, mx, my, pt);
        }

        @Override public List<? extends GuiEventListener> children() { return kids; }
        @Override public List<? extends NarratableEntry> narratables() { return new ArrayList<NarratableEntry>(kids); }
    }
}
