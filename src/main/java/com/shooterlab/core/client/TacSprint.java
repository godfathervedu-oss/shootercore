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
    static float charge = 1.0F, blend, blendOld, heaviness, heavinessWas, trailYaw, trailPitch, trailYawWas, trailPitchWas, lastYaw, lastPitch;
    static boolean freeing;
    static final Rig RIG = new Rig((int) System.nanoTime());
    private static final java.util.Map<String, Boolean> HEAVY = new java.util.concurrent.ConcurrentHashMap<>();
    static int lock;
    static boolean active;

    static boolean canStart() { return lock == 0 && charge >= 0.10F; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            charge = 1.0F; blend = blendOld = 0; lock = 0; active = false;
            RIG.reset(); heaviness = heavinessWas = 0; freeing = false;
            return;
        }
        active = CodArmorLink.present() && CodArmorLink.tacSprinting();
        blendOld = blend;
        blend += ((active ? 1.0F : 0.0F) - blend) * (active ? 0.32F : 0.55F);   // Double Time's easing
        if (blend < 0.001F) blend = 0;
        // Double Time's rig: weight by gun type, footfalls, and the turn lag of the gun
        heavinessWas = heaviness;
        heaviness += ((heavyGun(p.getMainHandItem()) ? 1.0F : 0.0F) - heaviness) * 0.25F;
        float speed = (float) Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
        float drop = (float) Math.max(0.0, -p.getDeltaMovement().y);
        RIG.tick(p.onGround(), speed, drop, heaviness);
        boolean nowFreeing = freeingOffHand(p);
        if (nowFreeing && !freeing) RIG.letGo();
        freeing = nowFreeing;
        trailYawWas = trailYaw;
        trailPitchWas = trailPitch;
        trailYaw = Mth.clamp((trailYaw + Mth.wrapDegrees(p.getYRot() - lastYaw)) * 0.66F, -28.0F, 28.0F);
        trailPitch = Mth.clamp((trailPitch + (p.getXRot() - lastPitch)) * 0.66F, -28.0F, 28.0F);
        lastYaw = p.getYRot();
        lastPitch = p.getXRot();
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

    static boolean heavyGun(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty() || stack.getTag() == null || !stack.getTag().contains("GunId")) return false;
        String id = stack.getTag().getString("GunId");
        Boolean known = HEAVY.get(id);
        if (known != null) return known;
        try {
            Object index = ((java.util.Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI")
                    .getMethod("getCommonGunIndex", net.minecraft.resources.ResourceLocation.class)
                    .invoke(null, new net.minecraft.resources.ResourceLocation(id))).orElse(null);
            if (index == null) return false;                          // gun data not loaded yet, ask again later
            String type = String.valueOf(index.getClass().getMethod("getType").invoke(index));
            boolean heavy = type.equals("sniper") || type.equals("mg") || type.equals("rpg");
            HEAVY.put(id, heavy);
            return heavy;
        } catch (Throwable t) { return false; }
    }

    static boolean freeingOffHand(LocalPlayer p) {
        return p != null && blend >= 0.35F && !heavyGun(p.getMainHandItem()) && ClientConfig.HR_ON.get() && gunInHand(p);
    }

    /** called from the patched TaCZ: the gun's own left hand is not drawn while the support arm is free */
    public static boolean leftHandFree() { return freeingOffHand(Minecraft.getInstance().player); }

    /** called from the patched TaCZ run animation: during the tactical sprint TaCZ must not play its sprint pose */
    public static boolean taczSprinting(Object player) {
        LocalPlayer p = (LocalPlayer) player;
        if (active && ClientConfig.HR_ON.get() && gunInHand(p)) return false;
        return p.isSprinting();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || blend < 0.01F || !ClientConfig.HR_ON.get() || e.getItemStack().isEmpty() || !gunInHand(p)) return;
        boolean weaponHand = e.getHand() == InteractionHand.MAIN_HAND;
        HumanoidArm arm = weaponHand ? p.getMainArm() : p.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float partial = e.getPartialTick();
        float now = Mth.lerp(partial, blendOld, blend);
        float heavy = Mth.lerp(partial, heavinessWas, heaviness);
        float scale = (float) (double) ClientConfig.HAND_MOTION.get();
        var ps = e.getPoseStack();
        if (weaponHand) {
            if (freeingOffHand(p) && p.getOffhandItem().isEmpty()) freeArm(e, -side, RIG.free.at(partial));
            raise(ps, side, now, partial, heavy, scale);
        } else {
            float swing = Mth.clamp(RIG.pitch.at(partial) / 12.0F, -1.0F, 1.0F);
            ps.translate(0.0, -swing * now * scale * 0.05, -swing * now * scale * 0.09);
            ps.mulPose(Axis.XP.rotationDegrees(-swing * now * scale * 18.0F));
        }
    }

    /** the support arm comes off the gun and is drawn on its own (Double Time's freeArm) */
    private static void freeArm(RenderHandEvent e, float side, float lift) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer)) return;
        float pitch = -18.0F + 10.0F * lift;
        if (pitch <= -16.0F) return;
        var ps = e.getPoseStack();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-side * (8.0F - 3.0F * Mth.clamp(lift, 0.0F, 1.0F))));
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.translate(side * 0.64000005F, -0.6F, -0.71999997F);
        ps.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
        ps.translate(side * -1.0F, 3.6F, 3.5F);
        ps.mulPose(Axis.ZP.rotationDegrees(side * 120.0F));
        ps.mulPose(Axis.XP.rotationDegrees(200.0F));
        ps.mulPose(Axis.YP.rotationDegrees(side * -135.0F));
        ps.translate(side * 5.6F, 0.0F, 0.0F);
        if (side < 0.0F) renderer.renderRightHand(ps, e.getMultiBufferSource(), e.getPackedLight(), mc.player);
        else renderer.renderLeftHand(ps, e.getMultiBufferSource(), e.getPackedLight(), mc.player);
        ps.popPose();
    }

    private static float trail(float was, float is, float partial) {
        return Mth.clamp(Mth.lerp(partial, was, is) * 0.25F, -7.0F, 7.0F);
    }

    private static void raise(com.mojang.blaze3d.vertex.PoseStack ps, float side, float now, float partial, float heavy, float scale) {
        float k = now * (float) (double) ClientConfig.HAND_SCALE.get();
        ps.mulPose(Axis.XP.rotationDegrees(-RIG.pitch.at(partial) * now * scale));
        ps.mulPose(Axis.YP.rotationDegrees(RIG.yaw.at(partial) * now * scale));
        float lag = Mth.lerp(heavy, 1.0F, 1.3F);
        ps.mulPose(Axis.YP.rotationDegrees(trail(trailYawWas, trailYaw, partial) * now * lag));
        ps.mulPose(Axis.XP.rotationDegrees(trail(trailPitchWas, trailPitch, partial) * now * lag));
        float x = (float) Mth.lerp((double) heavy, ClientConfig.L_X.get(), ClientConfig.H_X.get());
        float y = (float) Mth.lerp((double) heavy, ClientConfig.L_Y.get(), ClientConfig.H_Y.get());
        float z = (float) Mth.lerp((double) heavy, ClientConfig.L_Z.get(), ClientConfig.H_Z.get());
        float pitch = (float) Mth.lerp((double) heavy, ClientConfig.L_PITCH.get(), ClientConfig.H_PITCH.get());
        float yaw = (float) Mth.lerp((double) heavy, ClientConfig.L_YAW.get(), ClientConfig.H_YAW.get());
        float roll = (float) Mth.lerp((double) heavy, ClientConfig.L_ROLL.get(), ClientConfig.H_ROLL.get());
        ps.translate(side * x * k, y * k, z * k);
        ps.mulPose(Axis.ZP.rotationDegrees(side * RIG.roll.at(partial) * now * scale));
        ps.mulPose(Axis.XP.rotationDegrees(pitch * k));
        ps.mulPose(Axis.YP.rotationDegrees(side * yaw * k));
        ps.mulPose(Axis.ZP.rotationDegrees(side * roll * k));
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
