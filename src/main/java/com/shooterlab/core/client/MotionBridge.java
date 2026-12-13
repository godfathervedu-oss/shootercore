package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * The ONE place that decides which Epic Fight living motion the local player shows for our movement states.
 * Runs last (LOWEST priority) so Epic Fight / Epic ParCool defaults stay for everything we do not own.
 *  dive      -> ParCool DIVE animation (blends into crawl on landing)
 *  freefall  -> SKY_DIVE
 *  tactical sprint -> FAST_RUN (only replaces RUN)
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class MotionBridge {
    private static Method getPatch, getOriginal, inaction, getMotion, setMotion;
    private static Object DIVE, SKY_DIVE, FAST_RUN, SLIDING, RUN;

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
                RUN = field("yesman.epicfight.api.animation.LivingMotions", "RUN");
                Consumer<Object> handler = MotionBridge::handle;
                java.lang.reflect.Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.LOWEST, false, ev, handler);
            } catch (Throwable t) {
                // Epic Fight / Epic ParCool not present: nothing to bridge
            }
        });
    }

    private static void handle(Object event) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !ClientConfig.UNIFIED_EPIC.get()) return;
            Object patch = getPatch.invoke(event);
            if (patch == null || getOriginal.invoke(patch) != mc.player) return;
            if ((Boolean) inaction.invoke(event)) return;
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            Object motion = null;
            if (StanceController.diving && DIVE != null) motion = DIVE;
            else if (st == 1 && SLIDING != null) motion = SLIDING;
            else if (st == 7 && SKY_DIVE != null) motion = SKY_DIVE;
            else if (st == 2 && FAST_RUN != null && getMotion.invoke(event) == RUN) motion = FAST_RUN;
            if (motion != null) setMotion.invoke(event, motion);
        } catch (Throwable ignored) { }
    }
}
