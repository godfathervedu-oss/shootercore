package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Epic Fight motion decisions that belong to Shooter Core (everything else is Epic Fight / Epic ParCool / EPM as shipped):
 *  dolphin dive      -> ParCool DIVE motion
 *  prone after dive  -> Epic ParCool Momentum CRAWL_IDLE immediately (already lying down, no "going prone" animation)
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class MotionBridge {
    private static Method getPatch, getOriginal, inaction, getMotion, setMotion;
    private static Object DIVE, CRAWL_IDLE, CRAWL_ENTER, CRAWL_LEFT, CRAWL_RIGHT;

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
                DIVE = field("com.yesman.epicparcool.ParcoolLivingMotions", "DIVE");
                String em = "dev.spake404.epm.animation.EpmLivingMotions";
                CRAWL_IDLE = field(em, "CRAWL_IDLE"); CRAWL_ENTER = field(em, "CRAWL_ENTER");
                CRAWL_LEFT = field(em, "CRAWL_MOVE_LEFT"); CRAWL_RIGHT = field(em, "CRAWL_MOVE_RIGHT");
                Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                Consumer<Object> low = MotionBridge::handle;
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, ev, low);
            } catch (Throwable t) {
                // Epic Fight / Epic ParCool not present
            }
        });
    }

    private static void handle(Object event) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !ClientConfig.UNIFIED_EPIC.get()) return;
            Object patch = getPatch.invoke(event);
            if (patch == null || getOriginal.invoke(patch) != mc.player || (Boolean) inaction.invoke(event)) return;
            Object motion = null;
            if (StanceController.diving && DIVE != null) motion = DIVE;
            else if (StanceController.proneVirtual && StanceController.proneFromDive && CRAWL_IDLE != null) {
                skipCrawlEnter(mc.player);
                Object m = getMotion.invoke(event);
                if (m == CRAWL_ENTER || !(m == CRAWL_IDLE || m == CRAWL_LEFT || m == CRAWL_RIGHT)) motion = CRAWL_IDLE;
            }
            if (motion != null) setMotion.invoke(event, motion);
        } catch (Throwable ignored) { }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void skipCrawlEnter(Object player) {
        try {
            Field states = Class.forName("dev.spake404.epm.crawl.CrawlAnimationHandler").getDeclaredField("STATES");
            states.setAccessible(true);
            Object state = ((Map) states.get(null)).get(player);
            if (state == null) return;
            Field phase = state.getClass().getDeclaredField("phase");
            phase.setAccessible(true);
            Object now = phase.get(state);
            if (((Enum) now).name().equals("ENTER")) {
                for (Object c : now.getClass().getEnumConstants()) if (((Enum) c).name().equals("IDLE")) phase.set(state, c);
            }
        } catch (Throwable ignored) { }
    }
}
