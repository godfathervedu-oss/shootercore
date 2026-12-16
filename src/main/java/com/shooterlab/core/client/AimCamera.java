package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * THE aim camera. Every other aim camera in the pack (Epic Arsenal's ADS switch, TaCZ Addon's Better Aim Camera,
 * the old Shooter Core loop) is disabled, so aiming can no longer alternate between two different behaviours.
 *
 *  - Gun with a scope / red dot  -> first person while aiming, back to the exact view you had when you stop.
 *  - Gun with iron sights        -> stays in shoulder view and moves into a close over-the-shoulder (Resident Evil)
 *                                   camera. The player is turned onto the crosshair target every tick while aiming or
 *                                   firing, so the laser / bullets always go through the crosshair.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class AimCamera {
    private static Method opFrom, isAimM, progressM;
    private static Method ssGet, ssLook;
    private static Method iGunOrNull, getAttachmentId, getBuiltInAttachmentId;
    private static Object SCOPE;
    private static boolean init, tzOk, ssOk, optOk;

    private static boolean prevAim;
    private static String saved;
    /** 1 while the over-the-shoulder aim camera is wanted (tick level) */
    private static boolean overShoulder;
    /** frame-smoothed blend used by the camera offset + FOV */
    private static float blend;

    private static void init() {
        if (init) return;
        init = true;
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator");
            for (Method m : op.getMethods()) if (m.getName().equals("fromLocalPlayer")) opFrom = m;
            isAimM = op.getMethod("isAim");
            progressM = op.getMethod("getClientAimingProgress", float.class);
            tzOk = opFrom != null;
        } catch (Throwable t) { tzOk = false; }
        try {
            Class<?> ig = Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> at = Class.forName("com.tacz.guns.api.item.attachment.AttachmentType");
            iGunOrNull = ig.getMethod("getIGunOrNull", ItemStack.class);
            getAttachmentId = ig.getMethod("getAttachmentId", ItemStack.class, at);
            getBuiltInAttachmentId = ig.getMethod("getBuiltInAttachmentId", ItemStack.class, at);
            for (Object o : at.getEnumConstants()) if (o.toString().equals("SCOPE")) SCOPE = o;
            optOk = SCOPE != null;
        } catch (Throwable t) { optOk = false; }
        try {
            Class<?> ss = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
            ssGet = ss.getMethod("getInstance");
            ssLook = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing").getMethod("lookAtCrosshairTarget");
            ssOk = true;
        } catch (Throwable t) { ssOk = false; }
    }

    /** true while the TaCZ aim key is held (or the aim is still moving in). */
    static boolean aiming(LocalPlayer p) {
        init();
        if (!tzOk) return false;
        try {
            Object op = opFrom.invoke(null, p);
            return (Boolean) isAimM.invoke(op);
        } catch (Throwable t) { return false; }
    }

    static float aimProgress(LocalPlayer p) {
        init();
        if (!tzOk) return 0F;
        try {
            Object op = opFrom.invoke(null, p);
            return (Float) progressM.invoke(op, 1.0F);
        } catch (Throwable t) { return 0F; }
    }

    private static boolean isEmptyId(Object id) {
        return !(id instanceof ResourceLocation rl) || rl.getPath().equals("empty") || rl.getPath().isEmpty();
    }

    /** scope / red dot installed (or built in) on the held TaCZ gun */
    static boolean hasOptic(LocalPlayer p) {
        init();
        if (!optOk) return true; // unknown -> old behaviour (first person)
        try {
            ItemStack st = p.getMainHandItem();
            Object ig = iGunOrNull.invoke(null, st);
            if (ig == null) return false;
            if (!isEmptyId(getAttachmentId.invoke(ig, st, SCOPE))) return true;
            return !isEmptyId(getBuiltInAttachmentId.invoke(ig, st, SCOPE));
        } catch (Throwable t) { return true; }
    }

    public static float blend() { return blend; }
    public static boolean overShoulder() { return overShoulder; }

    private static boolean shoulderNow() { return CameraController.current().equals("SHOULDER_SURFING"); }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) { reset(); return; }
        if (mc.screen != null) {   // a menu closes the aim: give the third person view back, don't forget it
            if (saved != null) { CameraController.set(saved); saved = null; }
            reset();
            return;
        }
        try {
            init();
            boolean gun = ModeController.holdingGun(p);
            boolean aim = gun && aiming(p);
            String cur = CameraController.current();
            boolean justEntered = false;
            if (aim && !prevAim) {
                saved = null;
                if (cur.equals("SHOULDER_SURFING") && ClientConfig.SCOPED_AIM_FIRST_PERSON.get() && hasOptic(p)) {
                    saved = cur;
                    CameraController.set("FIRST_PERSON");
                    justEntered = true;
                }
            } else if (!aim && prevAim) {
                if (saved != null) { CameraController.set(saved); saved = null; }
            }
            // user switched the camera by hand while aiming: forget the saved view
            if (aim && !justEntered && saved != null && !cur.equals("FIRST_PERSON")) saved = null;   // the person changed view
            prevAim = aim;

            overShoulder = aim && saved == null && cur.equals("SHOULDER_SURFING");

            // line the player up with the crosshair target so the laser / bullets pass through the crosshair
            boolean firing = gun && mc.options.keyAttack.isDown();
            if (ssOk && cur.equals("SHOULDER_SURFING") && (overShoulder || firing)) {
                try { ssLook.invoke(ssGet.invoke(null)); } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
    }

    static void reset() {
        prevAim = false;
        saved = null;
        overShoulder = false;
    }

    /** per frame smoothing of the offset blend */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRender(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        float target = overShoulder ? 1F : 0F;
        float dt = Math.min(3F, Minecraft.getInstance().getDeltaFrameTime());
        float k = 1F - (float) Math.exp(-dt * 0.55F);
        blend += (target - blend) * k;
        if (Math.abs(target - blend) < 0.002F) blend = target;
    }

    // ----- Shoulder Surfing camera offset hook (registered by reflection, no compile-time dependency) -----
    private static Vec3 offset(Vec3 t) {
        float b = blend;
        if (b <= 0.001F) return t;
        double x = t.x * Mth.lerp(b, 1.0, ClientConfig.AIM_X_MUL.get());
        double y = t.y * Mth.lerp(b, 1.0, ClientConfig.AIM_Y_MUL.get());
        double z = t.z * Mth.lerp(b, 1.0, ClientConfig.AIM_Z_MUL.get());
        return new Vec3(x, y, z);
    }

    @SuppressWarnings("unchecked")
    static void setup() {
        {
            try {
                Class<?> cb = Class.forName("com.github.exopandora.shouldersurfing.api.callback.ITargetCameraOffsetCallback");
                InvocationHandler h = (proxy, m, args) -> {
                    switch (m.getName()) {
                        case "post":
                            try { return offset((Vec3) args[1]); } catch (Throwable t) { return args[1]; }
                        case "pre": return args[1];
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        case "toString": return "ShooterCoreAimOffset";
                        default: return null;
                    }
                };
                Object cbProxy = Proxy.newProxyInstance(cb.getClassLoader(), new Class<?>[]{cb}, h);
                Class<?> reg = Class.forName("com.github.exopandora.shouldersurfing.plugin.ShoulderSurfingRegistrar");
                Object inst = reg.getMethod("getInstance").invoke(null);
                Field f = reg.getDeclaredField("targetCameraOffsetCallbacks");
                f.setAccessible(true);
                ((List<Object>) f.get(inst)).add(cbProxy);
            } catch (Throwable t) {
                ShooterCore.LOGGER.warn("Shooter Core: could not hook the Shoulder Surfing aim offset: {}", t.toString());
            }
        }
    }
}
