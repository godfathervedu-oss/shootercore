package com.shooterlab.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Freefall / parachute view. The camera is never switched: first person stays first person, third person stays third.
 *  - first person: Epic Fight's animated first person model is switched on while you are in the air, so the arms you
 *    see are the third person arm animations (sky dive spread / holding the risers). CodArmor only draws the canopy and
 *    risers for entities that are rendered, which the local player is not in first person, so they are drawn here.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ParachuteView {
    private static Field animFp;
    private static float lastFall;
    private static int lastShake;
    private static boolean fpInit, restore, prevFp;
    private static Method chuteRender;
    private static boolean chuteInit;

    private static boolean air() {
        if (!ClientConfig.CHUTE_BODY_VIEW.get() || !CodArmorLink.present()) return false;
        int st = CodArmorLink.state();
        return st == 7 || st == 8;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { StanceController.reset(); AimCamera.reset(); return; }
        // small shake when you hit the ground after a drop
        if (mc.player.onGround()) { if (lastFall > 2.0F && mc.player.tickCount - lastShake > 20) { StanceController.shakeTicks = 5; lastShake = mc.player.tickCount; }
            lastFall = 0; }
        else lastFall = Math.max(mc.player.fallDistance, air() ? 3.0F : 0.0F);
        try {
            if (!fpInit) {
                fpInit = true;
                try { animFp = Class.forName("yesman.epicfight.config.ClientConfig").getField("enableAnimatedFirstPersonModel"); }
                catch (Throwable t) { animFp = null; }
            }
            if (animFp == null) return;
            if (air()) {
                if (!restore) { prevFp = animFp.getBoolean(null); restore = true; }
                animFp.setBoolean(null, true);
            } else if (restore) {
                animFp.setBoolean(null, prevFp);
                restore = false;
            }
        } catch (Throwable ignored) { }
    }

    static void restoreNow() {
        try { if (restore && animFp != null) animFp.setBoolean(null, prevFp); } catch (Throwable ignored) { }
        restore = false;
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !air() || !mc.options.getCameraType().isFirstPerson()) return;
        try {
            if (!chuteInit) {
                chuteInit = true;
                try {
                    for (Method m : Class.forName("com.example.codarmormod.client.ParachuteRenderer").getDeclaredMethods())
                        if (m.getName().equals("onRenderPlayerPost")) { m.setAccessible(true); chuteRender = m; }
                } catch (Throwable t) { chuteRender = null; }
            }
            if (chuteRender == null) return;
            float pt = e.getPartialTick();
            Vec3 cam = e.getCamera().getPosition();
            double x = Mth.lerp(pt, p.xo, p.getX()) - cam.x;
            double y = Mth.lerp(pt, p.yo, p.getY()) - cam.y;
            double z = Mth.lerp(pt, p.zo, p.getZ()) - cam.z;
            PoseStack ps = e.getPoseStack();
            ps.pushPose();
            ps.translate(x, y, z);
            MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
            PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(p);
            int light = mc.getEntityRenderDispatcher().getPackedLightCoords(p, pt);
            chuteRender.invoke(null, new RenderPlayerEvent.Post(p, renderer, pt, ps, buf, light));
            ps.popPose();
            buf.endBatch();
        } catch (Throwable ignored) { }
    }
}
