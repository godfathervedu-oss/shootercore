package com.shooterlab.core.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;

/** TaCZ: is the held gun a gun, and does it have a scope/optic attached? */
public class ScopeUtil {
    private static boolean init, ok;
    private static Method getGun, getAttachment;
    private static Object SCOPE;

    private static void init() {
        if (init) return;
        init = true;
        try {
            Class<?> ig = Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> at = Class.forName("com.tacz.guns.api.item.attachment.AttachmentType");
            getGun = ig.getMethod("getIGunOrNull", ItemStack.class);
            getAttachment = ig.getMethod("getAttachmentId", ItemStack.class, at);
            SCOPE = at.getField("SCOPE").get(null);
            ok = true;
        } catch (Throwable t) { ok = false; }
    }

    public static boolean holdingGun(LocalPlayer p) {
        init();
        try {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(p.getMainHandItem().getItem());
            if (k != null && k.getNamespace().equals("superbwarfare") && GunStyleSetup.isSbwGun(k.getPath())) return true;
        } catch (Throwable ignored) { }
        if (!ok) return false;
        try { return getGun.invoke(null, p.getMainHandItem()) != null; } catch (Throwable t) { return false; }
    }

    public static boolean holdingScopedGun(LocalPlayer p) {
        init();
        if (!ok) return false;
        try {
            ItemStack s = p.getMainHandItem();
            Object gun = getGun.invoke(null, s);
            if (gun == null) return false;
            Object id = getAttachment.invoke(gun, s, SCOPE);
            if (!(id instanceof ResourceLocation rl)) return false;
            return !rl.getPath().equals("empty");
        } catch (Throwable t) { return true; }
    }
}
