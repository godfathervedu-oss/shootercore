package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.*;

/** Tells Epic Arsenal which hand-pose style (pistol / smg / rifle / shotgun / bolt action / launcher / minigun) every Superb Warfare gun uses. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class GunStyleSetup {
    public static final Map<String, String[]> STYLES = new LinkedHashMap<>();
    static {
        STYLES.put("PISTOL", new String[]{"superbwarfare:glock_17", "superbwarfare:glock_18", "superbwarfare:m_1911", "superbwarfare:mp_443", "superbwarfare:taser", "superbwarfare:trachelium", "superbwarfare:secondary_cataclysm", "superbwarfare:insidious"});
        STYLES.put("SMG", new String[]{"superbwarfare:mp_5", "superbwarfare:vector"});
        STYLES.put("RIFLE", new String[]{"superbwarfare:ak_47", "superbwarfare:ak_12", "superbwarfare:m_4", "superbwarfare:hk_416", "superbwarfare:qbz_95", "superbwarfare:qbz_191", "superbwarfare:sks", "superbwarfare:rpk", "superbwarfare:m_60", "superbwarfare:m_2_hb", "superbwarfare:mk_14", "superbwarfare:devotion", "superbwarfare:bocek"});
        STYLES.put("SHOTGUN", new String[]{"superbwarfare:m_870", "superbwarfare:aa_12", "superbwarfare:homemade_shotgun"});
        STYLES.put("BOLT_ACTION", new String[]{"superbwarfare:m_98b", "superbwarfare:svd", "superbwarfare:k_98", "superbwarfare:mosin_nagant", "superbwarfare:awm", "superbwarfare:ntw_20", "superbwarfare:sentinel", "superbwarfare:hunting_rifle", "superbwarfare:marlin"});
        STYLES.put("LAUNCHER", new String[]{"superbwarfare:rpg", "superbwarfare:javelin", "superbwarfare:igla_9k38", "superbwarfare:m_79", "superbwarfare:ql_1031"});
        STYLES.put("MINIGUN", new String[]{"superbwarfare:minigun"});
    }

    public static boolean isSbwGun(String path) {
        for (String[] a : STYLES.values()) for (String s : a) if (s.endsWith(":" + path)) return true;
        return false;
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            try {
                Class<?> cfg = Class.forName("org.merlin204.epicarsenal.EpicArsenalConfig");
                for (Map.Entry<String, String[]> en : STYLES.entrySet()) {
                    try {
                        Object cv = cfg.getField(en.getKey()).get(null);
                        List<String> cur = new ArrayList<>((List<String>) cv.getClass().getMethod("get").invoke(cv));
                        boolean changed = false;
                        for (String id : en.getValue()) if (!cur.contains(id)) { cur.add(id); changed = true; }
                        if (changed) cv.getClass().getMethod("set", Object.class).invoke(cv, cur);
                    } catch (Throwable ignored) { }
                }
            } catch (Throwable ignored) { }
        });
    }
}
