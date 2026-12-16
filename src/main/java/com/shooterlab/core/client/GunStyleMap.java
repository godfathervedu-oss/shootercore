package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Third person hand/body animations for guns that are not TaCZ guns (Superb Warfare etc.): every gun is mapped to the
 * Epic Arsenal animation set of the matching TaCZ category (pistol, smg, rifle, shotgun, bolt action, launcher, minigun).
 * The matching Epic Fight capability files live in data/superbwarfare/capabilities/weapons/*.json.
 * First person is not touched.
 */
public class GunStyleMap {
    static final String[][] SBW = {
            {"PISTOL", "glock_17", "glock_18", "m_1911", "mp_443", "taser", "trachelium", "insidious"},
            {"SMG", "vector", "mp_5"},
            {"RIFLE", "ak_12", "ak_47", "hk_416", "m_4", "qbz_95", "qbz_191", "sks", "mk_14", "rpk", "m_60", "m_2_hb", "devotion", "svd", "secondary_cataclysm"},
            {"MINIGUN", "minigun"},
            {"SHOTGUN", "aa_12", "homemade_shotgun", "m_870"},
            {"BOLT_ACTION", "awm", "k_98", "mosin_nagant", "hunting_rifle", "ntw_20", "m_98b", "sentinel", "marlin"},
            {"LAUNCHER", "rpg", "m_79", "javelin", "igla_9k38", "ql_1031", "super_star_shooter"},
    };

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void setup() {
        try { setup0(); } catch (Throwable t) { ShooterCore.LOGGER.warn("Shooter Core: gun style map failed: {}", t.toString()); }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setup0() throws Throwable {
        if (!ClientConfig.NON_TACZ_GUN_ANIMS.get()) return;
        Class<?> cap = Class.forName("org.merlin204.epicarsenal.epicfight.item.GunCapability");
        Class<?> styles = Class.forName("org.merlin204.epicarsenal.epicfight.GunStyles");
        Field f = cap.getField("gunCapabilityStylesMap");
        Map<String, Object> map = (Map<String, Object>) f.get(null);
        int n = 0;
        for (String[] row : SBW) {
            Object style = Enum.valueOf((Class<Enum>) styles, row[0]);
            for (int i = 1; i < row.length; i++) { map.put("superbwarfare:" + row[i], style); n++; }
        }
        int other = 0;
        for (var key : net.minecraftforge.registries.ForgeRegistries.ITEMS.getKeys()) {
            String ns = key.getNamespace();
            if (ns.equals("tacz") || ns.equals("minecraft") || map.containsKey(key.toString())) continue;
            var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(key);
            if (item == null || !isGunClass(item.getClass())) continue;
            map.put(key.toString(), Enum.valueOf((Class<Enum>) styles, guess(key.getPath())));
            other++;
        }
        ShooterCore.LOGGER.info("Shooter Core: mapped {} guns from other mods", other);
        ShooterCore.LOGGER.info("Shooter Core: mapped {} Superb Warfare guns to Epic Arsenal animation sets", n);
    }

    /** a "...GunItem" class anywhere in the hierarchy; TaCZ guns are animated by the TaCZ compat already */
    private static boolean isGunClass(Class<?> c) {
        for (; c != null && c != net.minecraft.world.item.Item.class; c = c.getSuperclass()) {
            if (c.getName().startsWith("com.tacz.")) return false;
            if (c.getSimpleName().endsWith("GunItem")) return true;
        }
        return false;
    }

    private static String guess(String n) {
        if (n.matches(".*(pistol|glock|revolver|deagle|1911).*")) return "PISTOL";
        if (n.contains("smg") || n.matches(".*(uzi|mp5|mp7|vector|p90).*")) return "SMG";
        if (n.contains("shotgun")) return "SHOTGUN";
        if (n.matches(".*(sniper|awm|awp|bolt|kar98).*")) return "BOLT_ACTION";
        if (n.matches(".*(rpg|launcher|javelin|bazooka).*")) return "LAUNCHER";
        if (n.contains("minigun")) return "MINIGUN";
        return "RIFLE";
    }

    /** Superb Warfare: is the gun in the main hand one of ours? */
    static boolean isSbwGun(net.minecraft.world.item.ItemStack st) {
        if (st.isEmpty()) return false;
        var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(st.getItem());
        if (key == null || !key.getNamespace().equals("superbwarfare")) return false;
        String path = key.getPath();
        for (String[] row : SBW) for (int i = 1; i < row.length; i++) if (row[i].equals(path)) return true;
        return false;
    }
}
