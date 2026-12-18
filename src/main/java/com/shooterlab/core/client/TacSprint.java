package com.shooterlab.core.client;

import com.mojang.math.Axis;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Charge bar, FOV widening and the first person "high ready" hand pose of the tactical sprint. The values and the pose
 * come from the Double Time mod (1.57.2), which is NOT needed any more. The start / stop of the sprint itself is
 * {@link SprintController}; this class never touches the third person animation.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class TacSprint {
    static float charge = 1.0F, blend, blendOld;
    static int lock;
    static boolean active;

    static boolean canStart() { return lock == 0 && charge >= 0.10F; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) { charge = 1.0F; blend = blendOld = 0; lock = 0; active = false; return; }
        active = CodArmorLink.present() && CodArmorLink.tacSprinting();
        blendOld = blend;
        blend += ((active ? 1.0F : 0.0F) - blend) * (active ? 0.32F : 0.55F);   // Double Time's easing
        if (blend < 0.001F) blend = 0;
        double run = ClientConfig.TAC_RUN.get();
        if (active) {
            if (run > 0) charge -= 1.0F / (float) (run * 20.0);
            if (charge <= 0.0F) {
                charge = 0.0F;
                lock = (int) (ClientConfig.TAC_HOLD.get() * 20.0);
                SprintController.forceStop(p);
            }
        } else if (lock > 0) {
            lock--;
        } else if (charge < 1.0F) {
            charge = Math.min(1.0F, charge + 1.0F / (float) (ClientConfig.TAC_REFILL.get() * 20.0));
        }
        CodArmorLink.setEnergy(80.0F);   // CodArmor's own energy never limits us: this bar does
    }

    /** FOV width for this frame, 0 = normal, 0.30 = 30% wider */
    static float widen(float partial) {
        return (float) (double) ClientConfig.TAC_WIDEN.get() * Mth.lerp(partial, blendOld, blend);
    }

    private static boolean gunInHand(LocalPlayer p) {
        return ModeController.holdingGun(p) || GunStyleMap.isGunClass(p.getMainHandItem().getItem().getClass());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || e.getHand() != InteractionHand.MAIN_HAND || !ClientConfig.HR_ON.get()) return;
        float b = Mth.lerp(e.getPartialTick(), blendOld, blend);
        if (b < 0.01F || !gunInHand(p)) return;
        float side = p.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        var ps = e.getPoseStack();
        float bob = Mth.sin(p.walkDist * 2.2F) * b;                      // light footstep sway
        // turn the gun around where it sits in the hand (about where vanilla draws a held item), never around the camera
        float px = 0.56F * side, py = -0.50F, pz = -0.80F;
        ps.translate(ClientConfig.HR_X.get() * b * side, ClientConfig.HR_Y.get() * b + bob * 0.015, ClientConfig.HR_Z.get() * b);
        ps.translate(px, py, pz);
        ps.mulPose(Axis.ZP.rotationDegrees((float) (ClientConfig.HR_ROLL.get() * b) * side + bob * 1.5F));
        ps.mulPose(Axis.XP.rotationDegrees((float) (ClientConfig.HR_PITCH.get() * b)));
        ps.mulPose(Axis.YP.rotationDegrees((float) (ClientConfig.HR_YAW.get() * b) * side));
        ps.translate(-px, -py, -pz);
    }

    @SubscribeEvent
    public static void bar(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui || !ClientConfig.TAC_BAR.get()) return;
        if (!active && charge >= 0.999F) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = 80, x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() - 22 + ClientConfig.TAC_BAR_Y.get();
        g.fill(x - 1, y - 1, x + w + 1, y + 4, 0xAA000000);
        int color = lock > 0 ? 0xFFC83C3C : (charge < 0.25F ? 0xFFE0A030 : 0xFFE8E8E8);
        g.fill(x, y, x + (int) (w * charge), y + 3, color);
    }
}
