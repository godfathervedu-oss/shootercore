package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Third-person aim: the camera sits beside the shoulder, the gun does not. During the game tick (and only then) the player's
 * aim is turned toward the point under the crosshair, so bullets and the laser land where the crosshair is. The rotation is
 * restored at the end of the tick, so the camera never sees it.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class AimConverge {
    private static float dy, dp;
    private static boolean applied;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void start(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        try {
            applied = false;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || mc.level == null || mc.screen != null || !ClientConfig.AIM_CONVERGE.get()) return;
            if (mc.options.getCameraType().isFirstPerson() || !CameraController.aimNow || !ScopeUtil.holdingGun(p)) return;
            Camera cam = mc.gameRenderer.getMainCamera();
            if (!cam.isInitialized()) return;
            Vec3 pos = cam.getPosition();
            var lv = cam.getLookVector();
            Vec3 dir = new Vec3(lv.x(), lv.y(), lv.z());
            Vec3 far = pos.add(dir.scale(80.0));
            var hit = mc.level.clip(new ClipContext(pos, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 target = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
            Vec3 eye = p.getEyePosition();
            Vec3 v = target.subtract(eye);
            if (v.length() < 2.5) return;
            double flat = Math.sqrt(v.x * v.x + v.z * v.z);
            float wantYaw = (float) (Mth.atan2(v.z, v.x) * 57.2957763671875D) - 90.0F;
            float wantPitch = (float) -(Mth.atan2(v.y, flat) * 57.2957763671875D);
            dy = Mth.clamp(Mth.wrapDegrees(wantYaw - p.getYRot()), -20.0F, 20.0F);
            dp = Mth.clamp(wantPitch - p.getXRot(), -15.0F, 15.0F);
            p.setYRot(p.getYRot() + dy);
            p.setXRot(Mth.clamp(p.getXRot() + dp, -90.0F, 90.0F));
            applied = true;
        } catch (Throwable ignored) { applied = false; }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void end(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !applied) return;
        try {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                p.setYRot(p.getYRot() - dy); p.yRotO -= dy;
                p.setXRot(Mth.clamp(p.getXRot() - dp, -90.0F, 90.0F)); p.xRotO -= dp;
            }
        } catch (Throwable ignored) { }
        applied = false;
    }
}
