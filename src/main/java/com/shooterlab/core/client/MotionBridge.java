package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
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
 *  tactical sprint (third person) -> FAST_RUN, the "R run" (see TpsSprint)
 *  dive            -> DIVE pose until the ground is touched, then already-lying prone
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

    private static Class<?> livingMotionEvent;
    private static Object NONE, RELOAD, SHOT;

    /** the gun's arm pose sits on top of the body: take it off for the sprint and the parachute (reload stays) */
    private static void handleArms(Object event) {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            boolean chute = (st == 7 || st == 8) && !mc.options.getCameraType().isFirstPerson();
            if (NONE == null || !(TpsSprint.wanted() || chute)) return;
            Object m = event.getClass().getMethod("getMotion").invoke(event);
            DebugOverlay.arms = String.valueOf(m);
            if (m == RELOAD || m == SHOT) return;
            for (var method : event.getClass().getMethods())
                if (method.getName().equals("setMotion") && method.getParameterCount() == 1) { method.invoke(event, NONE); return; }
        } catch (Throwable ignored) { }
    }

    private static void listen(String type, Consumer<Object> handler) {
        try {
            net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                    EventPriority.class, boolean.class, Class.class, Consumer.class)
                    .invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, Class.forName(type), handler);
        } catch (Throwable t) { com.shooterlab.core.ShooterCore.LOGGER.warn("Shooter Core could not listen to {}", type, t); }
    }
    private static Object CRAWL_ENTER, CRAWL_IDLE, CRAWL_LEFT, CRAWL_RIGHT;

    @SubscribeEvent
    public static void lateSetup(FMLLoadCompleteEvent e) {
        e.enqueueWork(() -> {
            if (ClientConfig.UNIFIED_EPIC.get()) {
                try {
                    MinecraftForge.EVENT_BUS.unregister(
                            Class.forName("com.imperialarchitects.epictaczcompat.client.CompatClientEvents"));
                } catch (Throwable ignored) { }   // that mod is not installed
            }
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ViewportEvent.ComputeFov.class, FovHandler::onFov);
            listen("com.alrex.parcool.api.unstable.action.ParCoolActionEvent$TryToStart", TpsSprint::blockFastRun);
            listen("yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent$CompositeLayer", MotionBridge::handleArms);
            if (livingMotionEvent == null) return;
            try {
                Consumer<Object> late = MotionBridge::handleLate;
                net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class)
                        .invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, livingMotionEvent, late);
                listen(livingMotionEvent.getName(), DebugOverlay::body);
            } catch (Throwable t) { com.shooterlab.core.ShooterCore.LOGGER.warn("Shooter Core motion bridge failed: {}", t.toString()); }
        });
    }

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
                String em = "dev.spake404.epm.animation.EpmLivingMotions";
                CRAWL_ENTER = field(em, "CRAWL_ENTER"); CRAWL_IDLE = field(em, "CRAWL_IDLE");
                CRAWL_LEFT = field(em, "CRAWL_MOVE_LEFT"); CRAWL_RIGHT = field(em, "CRAWL_MOVE_RIGHT");
                livingMotionEvent = ev;
                NONE = field(lm, "NONE"); RELOAD = field(lm, "RELOAD"); SHOT = field(lm, "SHOT");
                Consumer<Object> early = MotionBridge::handleEarly;
                Consumer<Object> late = MotionBridge::handleLate;
                java.lang.reflect.Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                // LOW runs before Epic ParCool Momentum's LOWEST handlers; the late one is added at load complete
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOW, false, ev, early);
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
            Object m = getMotion.invoke(event);
        } catch (Throwable ignored) { }
    }

    private static void handleLate(Object event) {
        try {
            if (!mine(event)) return;
            Minecraft mc = Minecraft.getInstance();
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            Object motion = null;
            if (TpsSprint.wanted() && FAST_RUN != null) {
                motion = FAST_RUN;   // tactical sprint = the R run, last word
            } else if (StanceController.diving) {
                motion = DIVE;    // one dive pose for the whole flight: it rotates to flat and holds there
            } else if (StanceController.sliding && SLIDING != null) {
                motion = SLIDING;
                skipCrawlEnter(mc.player);   // no crawl "get down" clip fighting the slide
            } else if (StanceController.proneVirtual) {
                Object m = getMotion.invoke(event);
                boolean proneMotion = m == CRAWL_IDLE || m == CRAWL_LEFT || m == CRAWL_RIGHT || m == CRAWL_ENTER;
                if (StanceController.proneFromDive) {
                    // already lying down the moment the dive touches the ground: no "getting down" animation
                    skipCrawlEnter(mc.player);
                    if (!proneMotion || m == CRAWL_ENTER) motion = CRAWL_IDLE != null ? CRAWL_IDLE : CRAWL;
                } else if (!proneMotion) {
                    motion = CRAWL_IDLE != null ? CRAWL_IDLE : CRAWL;
                }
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

    /** Epic ParCool Momentum plays a ~2 s "enter crawl" clip first; move its state straight to idle */
    private static void skipCrawlEnter(Object player) {
        try {
            Field states = Class.forName("dev.spake404.epm.crawl.CrawlAnimationHandler").getDeclaredField("STATES");
            states.setAccessible(true);
            Object state = ((java.util.Map<?, ?>) states.get(null)).get(player);
            if (state == null) return;
            Field phase = state.getClass().getDeclaredField("phase");
            phase.setAccessible(true);
            Object now = phase.get(state);
            if (((Enum<?>) now).name().equals("ENTER")) {
                for (Object c : now.getClass().getEnumConstants())
                    if (((Enum<?>) c).name().equals("IDLE")) phase.set(state, c);
            }
        } catch (Throwable ignored) { }
    }
}
