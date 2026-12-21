package com.shooterlab.hub;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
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

    private static PlayerModel<AbstractClientPlayer> modelDefault;
    private static PlayerModel<AbstractClientPlayer> modelSlim;
    private static boolean model3dFailed;

    private static PlayerModel<AbstractClientPlayer> model(boolean slim) {
        Minecraft mc = Minecraft.getInstance();
        if (slim) {
            if (modelSlim == null) modelSlim = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            return modelSlim;
        }
        if (modelDefault == null) modelDefault = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        return modelDefault;
    }

    /** Real 3D turning model: the hat, jacket, sleeve and pants layers stand out from the body like in the game. */
    public static void renderBig(GuiGraphics g, ResourceLocation t, boolean slim, int cx, int topY, float scale, float time) {
        if (model3dFailed) {
            render(g, t, slim, cx, topY, scale, time);
            return;
        }
        try {
            PlayerModel<AbstractClientPlayer> m = model(slim);
            m.setAllVisible(true);
            m.young = false;
            PoseStack ps = g.pose();
            ps.pushPose();
            ps.translate(cx, topY + 8f * scale, 150f);
            float s = scale * 16f;
            ps.scale(s, s, -s);
            ps.mulPose(Axis.YP.rotationDegrees(155f + time * 1.4f));
            RenderSystem.enableDepthTest();
            Lighting.setupForEntityInInventory();
            m.renderToBuffer(ps, g.bufferSource().getBuffer(RenderType.entityTranslucent(t)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            g.flush();
            ps.popPose();
            Lighting.setupFor3DItems();
            RenderSystem.clear(256, Minecraft.ON_OSX);
        } catch (Throwable ex) {
            model3dFailed = true;
            ShooterHub.LOGGER.warn("3D skin preview disabled", ex);
            render(g, t, slim, cx, topY, scale, time);
        }
    }

    public static void renderEquippedBig(GuiGraphics g, int cx, int topY, float scale, float time) {
        renderBig(g, equippedTexture(), equippedSlim(), cx, topY, scale, time);
    }
}
