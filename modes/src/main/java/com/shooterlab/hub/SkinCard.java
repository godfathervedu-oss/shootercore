package com.shooterlab.hub;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Flat front view of a skin (works on the title screen where no player entity exists). */
public final class SkinCard {
    private SkinCard() {}

    /** the skin the player has equipped in the hub, else the Minecraft account skin */
    public static ResourceLocation equippedTexture() {
        String sel = ClientSkins.selected();
        if (sel != null && SkinCatalog.byId(sel) != null) return SkinCatalog.texture(sel);
        Minecraft mc = Minecraft.getInstance();
        return mc.getSkinManager().getInsecureSkinLocation(mc.getUser().getGameProfile());
    }

    public static boolean equippedSlim() {
        SkinEntry e = SkinCatalog.byId(ClientSkins.selected());
        return e != null && e.slim();
    }

    private static void part(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int u, int v) {
        g.blit(tex, x, y, w, h, (float) u, (float) v, w, h, 64, 64);
    }

    /** Draws the character 32 skin-pixels tall, centred horizontally on cx with its top at topY. */
    public static void render(GuiGraphics g, ResourceLocation t, boolean slim, int cx, int topY, float scale, float time) {
        float sway = (float) Math.sin(time * 0.05f) * 0.6f;
        int aw = slim ? 3 : 4;
        g.pose().pushPose();
        g.pose().translate(cx + sway, topY, 0);
        g.pose().scale(scale, scale, 1f);
        RenderSystem.enableBlend();
        part(g, t, -4, 0, 8, 8, 8, 8);            // head
        part(g, t, -4, 8, 8, 12, 20, 20);         // body
        part(g, t, -4 - aw, 8, aw, 12, 44, 20);   // right arm (viewer left)
        part(g, t, 4, 8, aw, 12, 36, 52);         // left arm
        part(g, t, -4, 20, 4, 12, 4, 20);         // right leg
        part(g, t, 0, 20, 4, 12, 20, 52);         // left leg
        part(g, t, -4, 0, 8, 8, 40, 8);           // hat layer
        part(g, t, -4, 8, 8, 12, 20, 36);         // jacket layer
        part(g, t, -4 - aw, 8, aw, 12, 44, 36);   // sleeve
        part(g, t, 4, 8, aw, 12, 52, 52);         // sleeve
        part(g, t, -4, 20, 4, 12, 4, 36);         // pants
        part(g, t, 0, 20, 4, 12, 4, 52);          // pants
        RenderSystem.disableBlend();
        g.pose().popPose();
    }

    public static void renderEquipped(GuiGraphics g, int cx, int topY, float scale, float time) {
        render(g, equippedTexture(), equippedSlim(), cx, topY, scale, time);
    }
}
