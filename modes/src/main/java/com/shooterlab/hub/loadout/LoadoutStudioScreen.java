package com.shooterlab.hub.loadout;

import com.mojang.math.Axis;
import com.shooterlab.hub.FlatButton;
import com.shooterlab.hub.SkinCard;
import com.shooterlab.hub.Theme;
import com.shooterlab.hub.lobby.ClassesSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loadout studio (works on the title screen, no map): 10 classes, primary/secondary, weapon categories,
 * rotating weapon view, attachment editor, blueprints (same weapon from other packs), your character.
 */
public class LoadoutStudioScreen extends Screen {
    private record Icon(int x, int y, ItemStack stack) {}

    private final Screen parent;
    private int cls;
    private int slot; // 0 primary, 1 secondary, 2 melee, 3 tactical, 4 lethal
    private static final String[] SLOT_NAMES = {"PRIMARY", "SECONDARY", "MELEE", "TACTICAL", "LETHAL"};

    private boolean gunSlot() {
        return slot <= 1;
    }

    private String itemOf(ClassStore.Cls c) {
        return slot == 2 ? c.meleeItem : slot == 3 ? c.tactical : c.lethal;
    }

    private void setItemOf(ClassStore.Cls c, String v) {
        if (slot == 2) c.meleeItem = v;
        else if (slot == 3) c.tactical = v;
        else c.lethal = v;
    }
    private String cat = "ALL";
    private int scroll;
    private String attSlot;
    private boolean variants;
    private float time;
    private boolean mode3d = true;
    private float zoom = 1f;
    private String toast = "";
    private long toastUntil;
    private ItemStack preview = ItemStack.EMPTY;
    private final List<Icon> icons = new ArrayList<>();
    private int listY, listH, rowH = 22, rightX, rightW;

    public LoadoutStudioScreen(Screen parent) {
        super(Component.literal("LOADOUT"));
        this.parent = parent;
        ClassStore.load();
        this.cls = ClassStore.get().active;
    }

    private ClassStore.Sel sel() {
        ClassStore.Cls c = ClassStore.get().classes.get(cls);
        return slot == 0 ? c.primary : c.secondary;
    }

    private List<Tacz.Gun> pool() {
        List<Tacz.Gun> out = new ArrayList<>();
        for (Tacz.Gun g : Tacz.guns()) {
            boolean pistolish = g.category().equals("PISTOL") || g.category().equals("LAUNCHER");
            if (g.category().equals("MELEE")) continue;
            if ((slot == 0) == pistolish) continue;
            if (!cat.equals("ALL") && !g.category().equals(cat)) continue;
            out.add(g);
        }
        return out;
    }

    private void refresh() {
        if (!gunSlot()) {
            ClassStore.Cls cc = ClassStore.get().classes.get(cls);
            preview = ItemStack.EMPTY;
            return;
        }
        ClassStore.Sel s = sel();
        Tacz.Gun gg = s.gun.isEmpty() ? null : Tacz.gun(s.gun);
        preview = s.gun.isEmpty() || (gg != null && !gg.display()) ? ItemStack.EMPTY : Tacz.gunStack(new net.minecraft.resources.ResourceLocation(s.gun), s.att);
    }

    private void toast(String m) {
        toast = m;
        toastUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    protected void init() {
        icons.clear();
        refresh();
        int W = width, H = height, gap = 3;
        // class tabs
        int tw = Math.max(16, Math.min(34, (W - 150) / 10 - gap));
        for (int i = 0; i < 10; i++) {
            final int idx = i;
            addRenderableWidget(new FlatButton(8 + i * (tw + gap), 22, tw, 18, Component.literal(Integer.toString(i + 1)),
                    ClassStore.get().active == i ? "*" : "", b -> {
                cls = idx;
                attSlot = null;
                variants = false;
                scroll = 0;
                rebuildWidgets();
            }));
        }
        addRenderableWidget(new FlatButton(W - 66, 6, 58, 16, Component.literal("BACK"), "", b -> onClose()));
        // slot switch (vertical list on the left)
        int lw = Math.max(90, (int) (W * 0.2));
        for (int i = 0; i < 5; i++) {
            final int si = i;
            addRenderableWidget(new FlatButton(8, 46 + i * 20, lw, 18, Component.literal(SLOT_NAMES[i]), slot == i ? "<" : "", b -> {
                slot = si;
                attSlot = null;
                variants = false;
                cat = "ALL";
                scroll = 0;
                rebuildWidgets();
            }));
        }
        // right panel
        rightW = Math.max(130, (int) (W * 0.34));
        rightX = W - rightW - 8;
        int y = 46;
        if (!gunSlot()) {
            addRenderableWidget(new FlatButton(rightX, y, rightW, 16, Component.literal(SLOT_NAMES[slot] + " - pick one"), "", b -> {}));
            y += 20;
        } else if (attSlot == null && !variants) {
            List<String> cats = new ArrayList<>();
            cats.add("ALL");
            for (String c : Tacz.CATS) {
                boolean pistolish = c.equals("PISTOL") || c.equals("LAUNCHER");
                if ((slot == 0) != pistolish) cats.add(c);
            }
            int cw = Math.max(34, (rightW - gap * (cats.size() - 1)) / cats.size());
            for (int i = 0; i < cats.size(); i++) {
                final String c = cats.get(i);
                addRenderableWidget(new FlatButton(rightX + i * (cw + gap), y, cw, 16, Component.literal(c.length() > 6 ? c.substring(0, 5) : c),
                        c.equals(cat) ? "." : "", b -> {
                    cat = c;
                    scroll = 0;
                    rebuildWidgets();
                }));
            }
            y += 20;
        } else {
            String title = variants ? "BLUEPRINTS" : "ATTACHMENT: " + attSlot.replace('_', ' ');
            addRenderableWidget(new FlatButton(rightX, y, rightW, 16, Component.literal("< " + title), "BACK", b -> {
                attSlot = null;
                variants = false;
                scroll = 0;
                rebuildWidgets();
            }));
            y += 20;
        }
        listY = y;
        listH = H - y - 34;
        int rows = Math.max(3, listH / rowH);
        List<Runnable> actions = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        List<String> hints = new ArrayList<>();
        List<ItemStack> stacks = new ArrayList<>();
        ClassStore.Sel s = gunSlot() ? sel() : new ClassStore.Sel();
        if (!gunSlot()) {
            ClassStore.Cls cc = ClassStore.get().classes.get(cls);
            String curId = itemOf(cc);
            labels.add("NONE (default kit)");
            hints.add(curId.isEmpty() ? "ON" : "");
            stacks.add(ItemStack.EMPTY);
            actions.add(() -> {
                setItemOf(cc, "");
                rebuildWidgets();
            });
            for (Extras.Item2 it : Extras.list(slot == 2 ? 0 : slot == 3 ? 1 : 2)) {
                labels.add(it.name());
                hints.add(it.id().equals(curId) ? "ON" : "");
                stacks.add(ItemStack.EMPTY);
                actions.add(() -> {
                    setItemOf(cc, it.id());
                    rebuildWidgets();
                });
            }
        } else if (attSlot != null && !s.gun.isEmpty()) {
            var rid = new net.minecraft.resources.ResourceLocation(s.gun);
            labels.add("NONE");
            hints.add(s.att.containsKey(attSlot) ? "" : "ON");
            stacks.add(ItemStack.EMPTY);
            actions.add(() -> {
                s.att.remove(attSlot);
                attSlot = null;
                rebuildWidgets();
            });
            for (Tacz.Att a : Tacz.attachments(rid, attSlot)) {
                labels.add(a.name());
                hints.add(a.id().toString().equals(s.att.get(attSlot)) ? "ON" : "");
                stacks.add(a.stack());
                actions.add(() -> {
                    s.att.put(attSlot, a.id().toString());
                    attSlot = null;
                    rebuildWidgets();
                });
            }
        } else if (variants) {
            Tacz.Gun cur = Tacz.gun(s.gun);
            if (cur != null) {
                for (Tacz.Gun g : Tacz.groups(Tacz.guns()).getOrDefault(cur.group(), List.of())) {
                    labels.add(g.name() + "  [" + g.id().getNamespace() + "]");
                    hints.add(g.id().toString().equals(s.gun) ? "ON" : "");
                    stacks.add(Tacz.icon(g.id()));
                    actions.add(() -> {
                        s.gun = g.id().toString();
                        s.att.clear();
                        variants = false;
                        rebuildWidgets();
                    });
                }
            }
        } else {
            Tacz.Gun cur = Tacz.gun(s.gun);
            for (List<Tacz.Gun> grp : Tacz.groups(pool()).values()) {
                Tacz.Gun rep = grp.get(0);
                boolean mine = cur != null && cur.group().equals(rep.group());
                labels.add(rep.name());
                hints.add(grp.size() > 1 ? "x" + grp.size() : (mine ? "ON" : ""));
                stacks.add(Tacz.icon(rep.id()));
                actions.add(() -> {
                    if (!mine) {
                        s.gun = rep.id().toString();
                        s.att.clear();
                    }
                    rebuildWidgets();
                });
            }
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, labels.size() - rows)));
        for (int i = 0; i < rows && scroll + i < labels.size(); i++) {
            final int k = scroll + i;
            int ry = listY + i * rowH;
            addRenderableWidget(new FlatButton(rightX, ry, rightW - 16, rowH - 2, Component.literal("      " + labels.get(k)), hints.get(k), b -> actions.get(k).run()));
            if (!stacks.get(k).isEmpty()) icons.add(new Icon(rightX + 2, ry + 1, stacks.get(k)));
        }
        addRenderableWidget(new FlatButton(rightX + rightW - 14, listY, 14, 18, Component.literal("^"), "", b -> {
            scroll = Math.max(0, scroll - 3);
            rebuildWidgets();
        }));
        addRenderableWidget(new FlatButton(rightX + rightW - 14, listY + 20, 14, 18, Component.literal("v"), "", b -> {
            scroll += 3;
            rebuildWidgets();
        }));
        // centre: attachment slots + blueprints
        int cx0 = 8 + lw + 8, cw = rightX - 8 - cx0;
        if (gunSlot() && !s.gun.isEmpty()) {
            var rid = new net.minecraft.resources.ResourceLocation(s.gun);
            List<String> slots = Tacz.slotsOf(rid);
            int bw = Math.max(70, (cw - gap * 2) / 3), by = H - 34 - 2 * 20 - 4;
            for (int i = 0; i < slots.size() && i < 6; i++) {
                final String sl = slots.get(i);
                String cur = s.att.get(sl);
                String label = sl.replace("EXTENDED_MAG", "MAG").replace('_', ' ') + ": " + (cur == null ? "-" : shorten(Tacz.attName(cur), 9));
                addRenderableWidget(new FlatButton(cx0 + (i % 3) * (bw + gap), by + (i / 3) * 20, bw, 18, Component.literal(label), "", b -> {
                    attSlot = sl;
                    variants = false;
                    scroll = 0;
                    rebuildWidgets();
                }));
            }
            Tacz.Gun g = Tacz.gun(s.gun);
            if (g != null && Tacz.groups(Tacz.guns()).getOrDefault(g.group(), List.of()).size() > 1) {
                addRenderableWidget(new FlatButton(cx0, by - 22, cw, 18, Component.literal("BLUEPRINTS (variants from other packs)"), "", b -> {
                    variants = true;
                    attSlot = null;
                    scroll = 0;
                    rebuildWidgets();
                }));
            }
        }
        // 3D view controls
        if (gunSlot() && !s.gun.isEmpty()) {
            int vx = 8 + lw + 8;
            addRenderableWidget(new FlatButton(vx, 66 + 5 * 17 + 4, 36, 16, Component.literal(mode3d ? "3D" : "ICON"), "", b -> {
                mode3d = !mode3d;
                rebuildWidgets();
            }));
            addRenderableWidget(new FlatButton(vx + 38, 66 + 5 * 17 + 4, 18, 16, Component.literal("-"), "", b -> zoom = Math.max(0.4f, zoom - 0.2f)));
            addRenderableWidget(new FlatButton(vx + 58, 66 + 5 * 17 + 4, 18, 16, Component.literal("+"), "", b -> zoom = Math.min(3f, zoom + 0.2f)));
        }
        // bottom
        int bw3 = Math.max(60, (rightX - 8 - 8 - gap * 2) / 3);
        addRenderableWidget(new FlatButton(8, H - 28, bw3, 22, Component.literal("EQUIP CLASS " + (cls + 1)), "", b -> {
            ClassStore.get().active = cls;
            persist("Class " + (cls + 1) + " equipped");
            rebuildWidgets();
        }));
        addRenderableWidget(new FlatButton(8 + bw3 + gap, H - 28, bw3, 22, Component.literal("SAVE"), "", b -> persist("Saved")));
        addRenderableWidget(new FlatButton(8 + 2 * (bw3 + gap), H - 28, bw3, 22, Component.literal("CLEAR SLOT"), "", b -> {
            if (gunSlot()) {
                s.gun = "";
                s.att.clear();
            } else setItemOf(ClassStore.get().classes.get(cls), "");
            rebuildWidgets();
        }));
    }

    private boolean itemsOff;

    /** icons of items that fail to draw must never crash the menu */
    private void safeItem(GuiGraphics g, ItemStack st, int x, int y) {
        if (itemsOff || st.isEmpty()) return;
        try {
            g.renderItem(st, x, y);
        } catch (Throwable t) {
            itemsOff = true;
            com.shooterlab.hub.ShooterHub.LOGGER.warn("item icon failed, icons switched off", t);
            try {
                g.pose().popPose();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String shorten(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 1) + ".";
    }

    private void persist(String msg) {
        ClassStore.save();
        ClassesSync.pushFromClient();
        toast(msg);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx >= rightX) {
            scroll = Math.max(0, scroll - (int) Math.signum(delta) * 2);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public void tick() {
        time++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "LOADOUT", 8, 8, Theme.ACCENT, false);
        g.drawString(font, "CLASS " + (cls + 1) + (ClassStore.get().active == cls ? "  (equipped)" : ""), 70, 8, Theme.TEXT_DIM, false);
        int lw = Math.max(90, (int) (width * 0.2));
        // character
        float scale = Math.max(1.6f, Math.min(4.5f, (height - 190) / 32f));
        int ccx = 8 + lw / 2, ctop = 150;
        SkinCard.renderEquippedBig(g, ccx, ctop, scale, time + pt);
        g.drawCenteredString(font, Minecraft.getInstance().getUser().getName(), ccx, (int) (ctop + 32 * scale + 4), Theme.TEXT);
        // weapon
        int cx0 = 8 + lw + 8, cw = rightX - 8 - cx0;
        ClassStore.Sel s = gunSlot() ? sel() : new ClassStore.Sel();
        ClassStore.Cls cc = ClassStore.get().classes.get(cls);
        String itemId = itemOf(cc);
        String title = !gunSlot()
                ? (itemId.isEmpty() ? SLOT_NAMES[slot] + ": default kit" : Extras.name(itemId))
                : s.gun.isEmpty() ? "EMPTY " + SLOT_NAMES[slot] : (Tacz.gun(s.gun) == null ? s.gun + " (not installed)" : Tacz.gun(s.gun).name() + (Tacz.gun(s.gun).display() ? "" : "  (no preview)"));
        g.drawCenteredString(font, title, cx0 + cw / 2, 48, Theme.TEXT);
        int sw = Math.min(86, cw / 3);
        if (gunSlot() && !s.gun.isEmpty()) {
            int[] st = Tacz.stats(new net.minecraft.resources.ResourceLocation(s.gun));
            String[] lab = {"DAMAGE", "FIRE RATE", "RANGE", "ACCURACY", "MOBILITY"};
            if (st != null) {
                for (int i = 0; i < 5; i++) {
                    int yy = 66 + i * 17;
                    g.drawString(font, lab[i], cx0, yy, Theme.TEXT_DIM, false);
                    g.fill(cx0, yy + 9, cx0 + sw, yy + 12, 0xFF2A2F36);
                    g.fill(cx0, yy + 9, cx0 + sw * st[i] / 100, yy + 12, i == 4 ? 0xFF4DA3FF : Theme.ACCENT);
                    g.drawString(font, Integer.toString(st[i]), cx0 + sw + 3, yy + 3, Theme.TEXT, false);
                }
            }
        }
        if (!preview.isEmpty()) {
            int boxH = height - 34 - 2 * 20 - 4 - 22 - 70;
            float sc = Math.max(3f, Math.min((cw - sw - 16) / 20f, boxH / 14f));
            float px = cx0 + sw + 16 + (cw - sw - 16) / 2f, py = 64 + boxH / 2f;
            int panX0 = cx0 + sw + 8, panY0 = 58, panX1 = cx0 + cw, panY1 = 64 + boxH + 6;
            g.fill(panX0, panY0, panX1, panY1, 0x66101418);
            g.fill(panX0, panY0, panX1, panY0 + 1, 0x33FFFFFF);
            g.enableScissor(panX0, panY0, panX1, panY1);
            boolean drawn = false;
            if (mode3d && Tacz.model3dOk()) drawn = Tacz.render3d(g, preview, px, py, sc * 5.5f * zoom, 35f + (time + pt) * 1.6f);
            if (!drawn) {
                g.pose().pushPose();
                g.pose().translate(px, py, 150);
                g.pose().mulPose(Axis.YP.rotationDegrees(28f * (float) Math.sin((time + pt) * 0.035)));
                g.pose().scale(sc * zoom, sc * zoom, sc * zoom);
                g.pose().translate(-8, -8, 0);
                safeItem(g, preview, 0, 0);
                g.pose().popPose();
            }
            g.disableScissor();
        } else {
            g.drawCenteredString(font, gunSlot() ? "Pick a weapon from the list" : "Pick one from the list (or keep the default kit)", cx0 + cw / 2, 90, Theme.TEXT_DIM);
        }
        super.render(g, mx, my, pt);
        for (Icon ic : icons) safeItem(g, ic.stack(), ic.x(), ic.y());
        if (System.currentTimeMillis() < toastUntil) {
            g.drawCenteredString(font, toast, width / 2, height - 44, Theme.ACCENT);
        }
    }

    @Override
    public void onClose() {
        ClassStore.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
