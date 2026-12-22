package com.shooterlab.hub.loadout;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tactical and lethal equipment found in the item registry (grenades, mines, flashes, smokes ...). */
public final class Extras {
    public record Item2(String id, String name, ItemStack stack) {}

    private static final String[] LETHAL = {"grenade", "frag", "claymore", "c4", "semtex", "molotov", "thermite", "throwing", "dynamite", "mine", "explosive"};
    private static final String[] TACTICAL = {"flash", "smoke", "stun", "decoy", "tear", "gas", "flare", "sensor", "tactical", "snapshot", "emp"};
    private static final String[] MELEE = {"knife", "katana", "machete", "tomahawk", "bayonet", "dagger", "kukri", "sickle", "scythe", "kunai", "baton", "hatchet", "karambit", "melee"};
    private static final String[] SKIP = {"ammo", "launcher", "magazine", "spawn_egg", "minecart", "bed", "block", "boat", "armor", "helmet", "chestplate", "leggings", "boots"};
    private static final String[] FIRST = {"mw19:frag_gn", "mw19:flash"};
    private static final Map<String, List<Item2>> cache = new HashMap<>();

    private Extras() {}

    private static boolean lrMelee(Item it) {
        for (Class<?> c = it.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().contains("lrtactical") && c.getSimpleName().contains("Melee")) return true;
        }
        return false;
    }

    /** kind 0 = melee, 1 = tactical, 2 = lethal */
    public static synchronized List<Item2> list(int kind) {
        String key = "K" + kind;
        List<Item2> c = cache.get(key);
        if (c != null && !c.isEmpty()) return c;
        List<Item2> out = new ArrayList<>();
        String[] words = kind == 0 ? MELEE : kind == 2 ? LETHAL : TACTICAL;
        for (var e : ForgeRegistries.ITEMS.getEntries()) {
            String id = e.getKey().location().toString();
            String ns = e.getKey().location().getNamespace();
            String path = e.getKey().location().getPath().toLowerCase(Locale.ROOT);
            if (ns.equals("minecraft") || ns.equals("tacz")) continue;
            boolean skip = false;
            for (String k : SKIP) if (path.contains(k)) skip = true;
            if (skip) continue;
            Item it = e.getValue();
            boolean hit = kind == 0 && lrMelee(it);
            for (String w : words) if (path.contains(w)) hit = true;
            if (!hit) continue;
            ItemStack st = new ItemStack(it);
            if (st.isEmpty()) continue;
            out.add(new Item2(id, st.getHoverName().getString() + "  [" + ns + "]", st));
            if (out.size() >= 80) break;
        }
        out.sort((a, b) -> {
            int fa = first(a.id()), fb = first(b.id());
            return fa != fb ? Integer.compare(fa, fb) : a.name().compareToIgnoreCase(b.name());
        });
        cache.put(key, out);
        return out;
    }

    private static int first(String id) {
        for (int i = 0; i < FIRST.length; i++) if (FIRST[i].equals(id)) return i;
        return 99;
    }

    public static ItemStack stack(String id) {
        if (id == null || id.isEmpty()) return ItemStack.EMPTY;
        for (int k = 0; k < 3; k++) for (Item2 i : list(k)) if (i.id().equals(id)) return i.stack();
        return ItemStack.EMPTY;
    }

    public static String name(String id) {
        if (id == null || id.isEmpty()) return "";
        for (int k = 0; k < 3; k++) for (Item2 i : list(k)) if (i.id().equals(id)) return i.name();
        return id;
    }
}
