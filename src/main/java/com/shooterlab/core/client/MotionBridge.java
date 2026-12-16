package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * The ONE place that decides which Epic Fight living motion the local player shows for our movement states.
 *  tactical sprint -> FAST_RUN, decided EARLY so Epic ParCool Momentum's Natural Sprinter picks the one-handed
 *                     Weapons-of-Miracles sprint animation for the weapon in hand (the "R run")
 *  dive            -> DIVE pose for the first ticks, then flat prone (CRAWL) until / after landing - never standing
 *  slide           -> SLIDING
 *  freefall        -> SKY_DIVE
 *  parachute       -> HANG_DOWN (both arms up on the risers, legs hanging)
 *  Superb Warfare gun + zoom -> AIM
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class MotionBridge {
    private static Method getPatch, getOriginal, inaction, getMotion, setMotion;
    private static Object DIVE, SKY_DIVE, FAST_RUN, SLIDING, RUN, CRAWL, HANG_DOWN, AIM, IDLE, WALK;
    private static Field sbwZoom;

    private static Object field(String cls, String name) {
        try { return Class.forName(cls).getField(name).get(null); } catch (Throwable t) { return null; }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            try {
                Class<?> ev = Class.forName("yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent$BaseLayer");
                Class<?> base = Class.forName("yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent");
                getPatch = ev.getMethod("getPlayerPatch");
                inaction = ev.getMethod("inaction");
                getMotion = base.getMethod("getMotion");
                setMotion = base.getMethod("setMotion", Class.forName("yesman.epicfight.api.animation.LivingMotion"));
                getOriginal = Class.forName("yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch").getMethod("getOriginal");
                String pm = "com.yesman.epicparcool.ParcoolLivingMotions";
                DIVE = field(pm, "DIVE"); SKY_DIVE = field(pm, "SKY_DIVE"); FAST_RUN = field(pm, "FAST_RUN"); SLIDING = field(pm, "SLIDING");
                CRAWL = field(pm, "CRAWL"); HANG_DOWN = field(pm, "HANG_DOWN");
                String lm = "yesman.epicfight.api.animation.LivingMotions";
                RUN = field(lm, "RUN"); AIM = field(lm, "AIM"); IDLE = field(lm, "IDLE"); WALK = field(lm, "WALK");
                try {
                    sbwZoom = Class.forName("com.atsuishio.superbwarfare.event.ClientEventHandler").getField("zoom");
                } catch (Throwable ignored) { sbwZoom = null; }
                Consumer<Object> early = MotionBridge::handleEarly;
                Consumer<Object> late = MotionBridge::handleLate;
                java.lang.reflect.Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                // LOW runs before Epic ParCool Momentum's LOWEST handler, LOWEST (registered later) runs after it
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOW, false, ev, early);
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, ev, late);
            } catch (Throwable t) {
                // Epic Fight / Epic ParCool not present: nothing to bridge
            }
        });
    }

    private static boolean mine(Object event) throws Throwable {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientConfig.UNIFIED_EPIC.get()) return false;
        Object patch = getPatch.invoke(event);
        return patch != null && getOriginal.invoke(patch) == mc.player;
    }

    /** tactical sprint: before Natural Sprinter reads the motion, so it chooses the weapon-specific sprint animation */
    private static void handleEarly(Object event) {
        try {
            if (!mine(event) || FAST_RUN == null) return;
            if (StanceController.diving || StanceController.sliding) return;
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            if (st == 2 && !(Boolean) inaction.invoke(event) && getMotion.invoke(event) == RUN) setMotion.invoke(event, FAST_RUN);
        } catch (Throwable ignored) { }
    }

    private static void handleLate(Object event) {
        try {
            if (!mine(event)) return;
            Minecraft mc = Minecraft.getInstance();
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            Object motion = null;
            if (StanceController.diving) {
                // dive pose up to the top of the jump, then flat prone for the rest of the fall (no standing in the middle)
                motion = StanceController.diveTicks < StanceController.DIVE_APEX || CRAWL == null ? DIVE : CRAWL;
            } else if (StanceController.sliding && SLIDING != null) {
                motion = SLIDING;
            } else if (StanceController.landedTicks < 8 && StanceController.proneVirtual && CRAWL != null) {
                motion = CRAWL;   // landing: hold the prone pose until ParCool's crawl animation has taken over
            } else if (st == 7 && SKY_DIVE != null) {
                motion = SKY_DIVE;
            } else if (st == 8 && HANG_DOWN != null) {
                motion = HANG_DOWN;
            } else if (sbwZoom != null && GunStyleMap.isSbwGun(mc.player.getMainHandItem()) && sbwZoom.getBoolean(null)
                    && AIM != null && !(Boolean) inaction.invoke(event)) {
                Object m = getMotion.invoke(event);
                if (m == IDLE || m == WALK) motion = AIM;
            }
            if (motion != null) setMotion.invoke(event, motion);
        } catch (Throwable ignored) { }
    }
}
