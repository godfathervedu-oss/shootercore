package com.shooterlab.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/**
 * Third person tactical sprint, owned by Shooter Core. CodArmor still decides when you sprint and how fast; what you SEE
 * (animation, widening, camera) is ours. First person is left to CodArmor.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class TpsSprint {
    private static boolean keysDone, warned;

    static boolean wanted() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.getCameraType().isFirstPerson() && CodArmorLink.present()
                && CodArmorLink.tacSprinting() && !StanceController.diving && !StanceController.sliding
                && !StanceController.proneVirtual;
    }

    /** puts the fast run clip on a motion slot no other mod uses for players */
    static boolean install(Object event, Object slot) {
        try {
            Object patch = event.getClass().getMethod("getPlayerPatch").invoke(event);
            Object animator = patch.getClass().getMethod("getAnimator").invoke(patch);
            Object clip = Class.forName("yesman.epicfight.api.animation.AnimationManager")
                    .getMethod("byKey", ResourceLocation.class)
                    .invoke(null, new ResourceLocation(ClientConfig.TPS_SPRINT_ANIM.get()));
            if (clip == null) throw new IllegalStateException("no animation " + ClientConfig.TPS_SPRINT_ANIM.get());
            Class.forName("yesman.epicfight.api.animation.Animator").getMethod("addLivingAnimation",
                            Class.forName("yesman.epicfight.api.animation.LivingMotion"),
                            Class.forName("yesman.epicfight.api.asset.AssetAccessor"))
                    .invoke(animator, slot, clip);
            return true;
        } catch (Throwable t) {
            if (!warned) { warned = true; ShooterCore.LOGGER.warn("TPS sprint animation failed", t); }
            return false;
        }
    }

    /** ParCool's fast run is switched off completely, however it was going to start */
    static void blockFastRun(Object event) {
        try {
            Object action = event.getClass().getMethod("getAction").invoke(event);
            if (action.getClass().getSimpleName().equals("FastRun"))
                ((net.minecraftforge.eventbus.api.Event) event).setCanceled(true);
        } catch (Throwable ignored) { }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        if (!keysDone) {
            keysDone = true;
            for (KeyMapping km : mc.options.keyMappings) {
                String n = km.getName();
                if (n.equals("key.parcool.FastRun") || n.equals("key.shouldersurfing.swap_shoulder")
                        || n.equals("key.shouldersurfing.adjust_camera_left")
                        || n.equals("key.shouldersurfing.adjust_camera_right")
                        || (n.equals("key.epicfight.switch_mode") && ClientConfig.UNIFIED_EPIC.get()))
                    km.setKey(InputConstants.UNKNOWN);
            }
            KeyMapping.resetMapping();
        }
        keepShoulder();
    }

    /** the character stays on one side of the screen */
    private static void keepShoulder() {
        try {
            Object cfg = Class.forName("com.github.exopandora.shouldersurfing.config.Config").getField("CLIENT").get(null);
            double x = (Double) cfg.getClass().getMethod("getOffsetX").invoke(cfg);
            boolean left = !ClientConfig.SHOULDER_SIDE.get().equalsIgnoreCase("right");
            if (left ? x > 0 : x < 0) cfg.getClass().getMethod("swapShoulder").invoke(cfg);
        } catch (Throwable ignored) { }
    }

    /** no roll from other mods while sprinting in third person */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAngles(ViewportEvent.ComputeCameraAngles e) {
        if (StanceController.shakeTicks <= 0 && wanted()) e.setRoll(0.0F);
    }

    /** TaCZ keeps playing the inspect clip over a reload: break out of it as the reload key goes down */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || e.getAction() != 1) return;
        for (KeyMapping km : mc.options.keyMappings) {
            if (!km.getName().equals("key.tacz.reload.desc") || !km.matches(e.getKey(), e.getScanCode())) continue;
            try {
                ItemStack gun = p.getMainHandItem();
                Optional<?> display = (Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI")
                        .getMethod("getGunDisplay", ItemStack.class).invoke(null, gun);
                if (display.isEmpty()) return;
                Object machine = display.get().getClass().getMethod("getAnimationStateMachine").invoke(display.get());
                if (machine != null) machine.getClass().getMethod("trigger", String.class).invoke(machine, "inspect_break_out");
            } catch (Throwable ignored) { }
        }
    }
}
