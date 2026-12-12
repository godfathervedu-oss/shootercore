package com.shooterlab.core.client;

import com.mojang.blaze3d.platform.InputConstants;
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

/** "Mod Keybinds": tab 1 = action keys (rebind), tab 2 = menu keys (rebind + select / deselect). */
public class KeybindsScreen extends Screen {
    private final Screen parent;
    private KeybindManager.Kind tab;
    private KeyList list;
    KeyMapping listening;

    public KeybindsScreen(Screen parent, KeybindManager.Kind tab) {
        super(Component.literal("Mod Keybinds"));
        this.parent = parent;
        this.tab = tab;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        this.addRenderableWidget(Button.builder(Component.literal((tab == KeybindManager.Kind.ACTION ? "> " : "") + "Action Keybinds"),
                b -> { tab = KeybindManager.Kind.ACTION; this.rebuildWidgets(); }).bounds(cx - 154, 28, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal((tab == KeybindManager.Kind.MENU ? "> " : "") + "Menu Keybinds"),
                b -> { tab = KeybindManager.Kind.MENU; this.rebuildWidgets(); }).bounds(cx + 4, 28, 150, 20).build());
        list = new KeyList(this.minecraft, this.width, this.height, 54, this.height - 34);
        for (KeyMapping km : KeybindManager.all(tab)) list.add(new KeyEntry(km));
        this.addWidget(list);
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(cx - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g);
        list.render(g, mx, my, pt);
        g.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (listening != null) {
            listening.setKey(key == 256 ? InputConstants.UNKNOWN : InputConstants.getKey(key, scan));
            finishListening();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (listening != null) {
            listening.setKey(InputConstants.Type.MOUSE.getOrCreate(button));
            finishListening();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    private void finishListening() {
        listening = null;
        KeyMapping.resetMapping();
        this.minecraft.options.save();
        this.rebuildWidgets();
    }

    @Override
    public void onClose() { this.minecraft.setScreen(parent); }

    class KeyList extends ContainerObjectSelectionList<KeyEntry> {
        KeyList(Minecraft mc, int w, int h, int top, int bottom) { super(mc, w, h, top, bottom, 24); }
        void add(KeyEntry e) { this.addEntry(e); }
        @Override public int getRowWidth() { return 330; }
        @Override protected int getScrollbarPosition() { return this.width / 2 + 170; }
    }

    class KeyEntry extends ContainerObjectSelectionList.Entry<KeyEntry> {
        final KeyMapping km;
        final Button keyBtn, resetBtn, toggleBtn;
        final List<AbstractWidget> kids = new ArrayList<>();

        KeyEntry(KeyMapping km) {
            this.km = km;
            boolean off = KeybindManager.isDeselected(km);
            keyBtn = Button.builder(label(), b -> { listening = km; b.setMessage(Component.literal("> press a key <")); })
                    .bounds(0, 0, 96, 20).build();
            resetBtn = Button.builder(Component.literal("Reset"), b -> {
                km.setKey(km.getDefaultKey()); KeyMapping.resetMapping(); minecraft.options.save(); KeybindsScreen.this.rebuildWidgets();
            }).bounds(0, 0, 40, 20).build();
            toggleBtn = Button.builder(Component.literal(off ? "OFF" : "ON"), b -> {
                if (KeybindManager.isDeselected(km)) KeybindManager.reselect(km); else KeybindManager.deselect(km);
                KeybindsScreen.this.rebuildWidgets();
            }).bounds(0, 0, 34, 20).build();
            kids.add(keyBtn);
            kids.add(resetBtn);
            if (tab == KeybindManager.Kind.MENU) kids.add(toggleBtn);
        }

        Component label() {
            return km.isUnbound() ? Component.literal("Unbound") : km.getTranslatedKeyMessage();
        }

        @Override
        public void render(GuiGraphics g, int idx, int top, int left, int width, int height, int mx, int my, boolean hov, float pt) {
            String name = Component.translatable(km.getName()).getString();
            if (name.length() > 34) name = name.substring(0, 34);
            g.drawString(font, name, left, top + 6, 0xFFFFFF);
            int x = left + width - 96 - 44 - (tab == KeybindManager.Kind.MENU ? 38 : 0);
            keyBtn.setX(x); keyBtn.setY(top); keyBtn.render(g, mx, my, pt);
            resetBtn.setX(x + 98); resetBtn.setY(top); resetBtn.render(g, mx, my, pt);
            if (tab == KeybindManager.Kind.MENU) { toggleBtn.setX(x + 140); toggleBtn.setY(top); toggleBtn.render(g, mx, my, pt); }
        }

        @Override public List<? extends GuiEventListener> children() { return kids; }
        @Override public List<? extends NarratableEntry> narratables() { return new ArrayList<NarratableEntry>(kids); }
    }
}
