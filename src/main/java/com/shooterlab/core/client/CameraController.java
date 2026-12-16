package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/**
 * The only camera controller in the pack (Epic Arsenal's and TaCZ Addon's camera logic are switched off).
 *  F5 : cycle first person -> shoulder view -> third person front
 *  F4 : first person <-> shoulder view
 *  Aiming: goes to first person, and returns to the exact view you had when you stop aiming.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class CameraController {
    private static Method opFrom, isAim, progress, ssGet, ssChange, perspCurrent;
    private static String lastStable = "FIRST_PERSON";
    private static int enforce, stable;
    private static Class<?> perspClass;
    private static boolean init, ssOk, tzOk;
    static volatile boolean aimNow;
    private static String saved = null;
    private static boolean prevAim;

    private static void init() {
        if (init) return;
        init = true;
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator");
            for (Method m : op.getMethods()) if (m.getName().equals("fromLocalPlayer")) opFrom = m;
            progress = op.getMethod("getClientAimingProgress", float.class);
            isAim = op.getMethod("isAim");
            tzOk = true;
        } catch (Throwable t) { tzOk = false; }
        try {
            Class<?> ss = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
            ssGet = ss.getMethod("getInstance");
            perspClass = Class.forName("com.github.exopandora.shouldersurfing.api.model.Perspective");
            perspCurrent = perspClass.getMethod("current");
            ssChange = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing").getMethod("changePerspective", perspClass);
            ssOk = true;
        } catch (Throwable t) { ssOk = false; }
    }

    private static boolean aiming(LocalPlayer p) {
        if (!tzOk) return false;
        try {
            Object op = opFrom.invoke(null, p);
            if ((Boolean) isAim.invoke(op)) return true;
            return progress != null && ((Float) progress.invoke(op, 1.0F)) > 0.02F;
        } catch (Throwable t) { return false; }
    }

    static String current() {
        Minecraft mc = Minecraft.getInstance();
        if (ssOk) { try { return String.valueOf(perspCurrent.invoke(null)); } catch (Throwable ignored) { } }
        return switch (mc.options.getCameraType()) {
            case FIRST_PERSON -> "FIRST_PERSON";
            case THIRD_PERSON_BACK -> "THIRD_PERSON_BACK";
            default -> "THIRD_PERSON_FRONT";
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void set(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (ssOk) {
            try {
                ssChange.invoke(ssGet.invoke(null), Enum.valueOf((Class<Enum>) perspClass, name));
                return;
            } catch (Throwable ignored) { }
        }
        mc.options.setCameraType(name.equals("FIRST_PERSON") ? CameraType.FIRST_PERSON
                : name.equals("THIRD_PERSON_FRONT") ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
    }

    static void reset() {
        if (chuteFirst) { SsrOffsets.set("offsetX", ox); SsrOffsets.set("offsetY", oy); SsrOffsets.set("offsetZ", oz); }
        if (reActive) { SsrOffsets.set("offsetX", rx); SsrOffsets.set("offsetZ", rz); }
        chuteFirst = reActive = chuteWas = false; saved = null; enforce = 0; aimNow = false; prevAim = false;
    }

    static boolean chuteWas, chuteFirst, reActive;
    static int suspend;
    private static double ox, oy, oz, rx, rz;

    /** Runs before every rendered frame: Minecraft's default third person can never be on screen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRender(TickEvent.RenderTickEvent e) {
        try { render0(e); } catch (Throwable ignored) { }
    }

    private static void render0(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || !ClientConfig.BLOCK_DEFAULT_THIRD.get() || suspend > 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        init();
        if (!ssOk) return;
        if (current().equals("THIRD_PERSON_BACK")) {
            String target = saved != null ? saved : (aiming(mc.player) ? "FIRST_PERSON" : "SHOULDER_SURFING");
            set(target);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { onTick0(e); } catch (Throwable ignored) { }
    }

    private static void onTick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (suspend > 0) suspend--;
        init();
        while (Keys.SHOULDER.consumeClick()) {
            set(current().equals("SHOULDER_SURFING") ? "FIRST_PERSON" : "SHOULDER_SURFING");
            saved = null;
        }
        while (Keys.CYCLE.consumeClick()) {
            String c = current();
            if (c.equals("FIRST_PERSON")) set(ssOk ? "SHOULDER_SURFING" : "THIRD_PERSON_BACK");
            else if (c.equals("SHOULDER_SURFING") || c.equals("THIRD_PERSON_BACK")) set("THIRD_PERSON_FRONT");
            else set("FIRST_PERSON");
            saved = null;
        }
        boolean chute = ClientConfig.CHUTE_THIRD_PERSON.get() && CodArmorLink.present() && (CodArmorLink.state() == 7 || CodArmorLink.state() == 8);
        if (chute && !chuteWas) {
            // keep the view you chose; in first person the camera moves to the eye of the (third-person) body model so the arm animation is visible
            if (current().equals("FIRST_PERSON")) {
                chuteFirst = true;
                ox = SsrOffsets.get("offsetX"); oy = SsrOffsets.get("offsetY"); oz = SsrOffsets.get("offsetZ");
                SsrOffsets.set("offsetX", 0.0); SsrOffsets.set("offsetY", 0.0); SsrOffsets.set("offsetZ", 0.0);
                set("SHOULDER_SURFING");
            }
        } else if (!chute && chuteWas && chuteFirst) {
            SsrOffsets.set("offsetX", ox); SsrOffsets.set("offsetY", oy); SsrOffsets.set("offsetZ", oz);
            set("FIRST_PERSON");
            chuteFirst = false;
        }
        chuteWas = chute;
        boolean aim = aiming(p);
        String c = current();
        if (!aim && enforce == 0) lastStable = c;
        boolean reAim = ClientConfig.RE_AIM.get() && ScopeUtil.holdingGun(p) && !ScopeUtil.holdingScopedGun(p) && !chuteFirst;
        if (aim && !prevAim) {
            enforce = 0;
            if (reAim && !lastStable.equals("FIRST_PERSON")) {            // iron sights: stay in third person, Resident Evil style
                saved = null;
                rx = SsrOffsets.get("offsetX"); rz = SsrOffsets.get("offsetZ"); reActive = true;
                SsrOffsets.set("offsetX", rx * ClientConfig.RE_AIM_X.get() / 100.0);
                SsrOffsets.set("offsetZ", rz * ClientConfig.RE_AIM_Z.get() / 100.0);
            } else if (!lastStable.equals("FIRST_PERSON")) { saved = lastStable; if (!c.equals("FIRST_PERSON")) set("FIRST_PERSON"); }
            else saved = null;
        } else if (!aim && prevAim && reActive) {
            SsrOffsets.set("offsetX", rx); SsrOffsets.set("offsetZ", rz); reActive = false;
        } else if (!aim && prevAim && saved != null) {
            enforce = 1; stable = 0;
        }
        if (!aim && enforce > 0 && saved != null) {
            enforce++;
            if (!c.equals(saved)) { set(saved); stable = 0; } else stable++;
            if (stable >= 15 || enforce > 150) { enforce = 0; saved = null; }
        }
        if (aim) enforce = 0;
        prevAim = aim;
        aimNow = aim;
    }
}
