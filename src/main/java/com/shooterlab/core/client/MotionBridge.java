package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * The ONE place that decides which Epic Fight living motion the local player shows for our movement states.
 *  tactical sprint (CodArmor state 2) -> FAST_RUN, chosen BEFORE Epic ParCool Momentum so its Natural Sprinter (WoM) one-hand run applies
 *  dive      -> DIVE, switching to CRAWL a few ticks before landing, CRAWL held until ParCool's crawl takes over
 *  slide     -> SLIDING          freefall -> SKY_DIVE        parachute -> RIDE_ZIPLINE_FORWARD (both arms overhead, hanging)
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class MotionBridge {
    private static Method getPatch, getOriginal, inaction, getMotion, setMotion;
    private static Object DIVE, SKY_DIVE, FAST_RUN, SLIDING, CRAWL, ZIPLINE, RUN;

    private static Object field(String cls, String name) {
        try { return Class.forName(cls).getField(name).get(null); } catch (Throwable t) { return null; }
    }

    @SubscribeEvent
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
                CRAWL = field(pm, "CRAWL"); ZIPLINE = field(pm, "RIDE_ZIPLINE_FORWARD");
                RUN = field("yesman.epicfight.api.animation.LivingMotions", "RUN");
                Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                Consumer<Object> high = MotionBridge::handleHigh;
                Consumer<Object> low = MotionBridge::handleLow;
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.HIGHEST, false, ev, high);
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, ev, low);
            } catch (Throwable t) {
                // Epic Fight / Epic ParCool not present
            }
        });
    }

    private static boolean mine(Object event) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientConfig.UNIFIED_EPIC.get()) return false;
        Object patch = getPatch.invoke(event);
        return patch != null && getOriginal.invoke(patch) == mc.player && !(Boolean) inaction.invoke(event);
    }

    private static void handleHigh(Object event) {
        try {
            if (!mine(event)) return;
            if (CodArmorLink.present() && CodArmorLink.state() == 2 && FAST_RUN != null && getMotion.invoke(event) == RUN)
                setMotion.invoke(event, FAST_RUN);
        } catch (Throwable ignored) { }
    }

    private static void handleLow(Object event) {
        try {
            if (!mine(event)) return;
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            Object motion = null;
            if (StanceController.diving && DIVE != null) {
                motion = (StanceController.predTicks <= 5 && CRAWL != null) ? CRAWL : DIVE;
            } else if (StanceController.landedTicks < 14 && StanceController.proneVirtual && CRAWL != null) {
                motion = CRAWL;
            } else if (st == 1 && SLIDING != null) motion = SLIDING;
            else if (st == 8 && ZIPLINE != null) motion = ZIPLINE;
            else if (st == 7 && SKY_DIVE != null) motion = SKY_DIVE;
            if (motion != null) setMotion.invoke(event, motion);
        } catch (Throwable ignored) { }
    }
}
