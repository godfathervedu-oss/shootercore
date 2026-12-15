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
 * Tactical sprint (CodArmor) uses the exact Epic Fight "R run": the motion is set to FAST_RUN and Epic ParCool Momentum's
 * Natural Sprinter handler (one-hand WoM sprint, gun aware) is called directly, so it no longer depends on listener order.
 * All other poses (slide, prone, dive, parachute...) are the vanilla CodArmor poses (see ModeController).
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class MotionBridge {
    private static Method getPatch, getOriginal, inaction, getMotion, setMotion, epmChoose;
    private static Object FAST_RUN, RUN;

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
                FAST_RUN = field("com.yesman.epicparcool.ParcoolLivingMotions", "FAST_RUN");
                RUN = field("yesman.epicfight.api.animation.LivingMotions", "RUN");
                try { epmChoose = Class.forName("dev.spake404.epm.naturalsprinter.NaturalSprinterFastRunHandler").getMethod("chooseFastRunAnimation", ev); } catch (Throwable t) { epmChoose = null; }
                Method add = net.minecraftforge.eventbus.api.IEventBus.class.getMethod("addListener",
                        EventPriority.class, boolean.class, Class.class, Consumer.class);
                Consumer<Object> high = MotionBridge::handle;
                add.invoke(MinecraftForge.EVENT_BUS, EventPriority.HIGHEST, false, ev, high);
            } catch (Throwable t) {
                // Epic Fight / Epic ParCool not present
            }
        });
    }

    private static void handle(Object event) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !ClientConfig.UNIFIED_EPIC.get() || FAST_RUN == null) return;
            Object patch = getPatch.invoke(event);
            if (patch == null || getOriginal.invoke(patch) != mc.player || (Boolean) inaction.invoke(event)) return;
            boolean tac = CodArmorLink.present() && (CodArmorLink.state() == 2 || CodArmorLink.tacSprinting());
            if (!tac || ModeController.movementOwnsPose()) return;
            Object m = getMotion.invoke(event);
            if (m == RUN || m == FAST_RUN) {
                setMotion.invoke(event, FAST_RUN);
                if (epmChoose != null) epmChoose.invoke(null, event);
            }
        } catch (Throwable ignored) { }
    }
}
