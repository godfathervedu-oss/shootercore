package com.shooterlab.hub.lod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Block name to far-terrain colour (generated from the offline baker table). */
public final class LodColors {
    private LodColors() {}
    public static final Set<String> SKIP = new HashSet<>();
    private static final Map<String, int[]> BASE = new HashMap<>();
    private static final Map<String, int[]> DYE = new HashMap<>();
    private static final String[] SUF = {"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button", "_trapdoor", "_door", "_sign", "_wall_sign", "_carpet", "_stained_glass_pane", "_stained_glass", "_glazed_terracotta", "_concrete_powder", "_concrete", "_terracotta", "_wool", "_banner", "_bed", "_shulker_box", "_candle"};
    private static final String[] DYE_KINDS = {"concrete","concrete_powder","wool","carpet","terracotta","glazed_terracotta","stained_glass","stained_glass_pane","banner","bed","shulker_box","candle"};
    static {
        for (String s : new String[]{"activator_rail", "air", "allium", "azalea", "azure_bluet", "bamboo", "barrier", "big_dripleaf", "birch_sign", "birch_wall_sign", "blue_orchid", "brown_mushroom", "cave_air", "chain", "cobweb", "cornflower", "crimson_roots", "dandelion", "dead_bush", "detector_rail", "end_rod", "fern", "fire", "flowering_azalea", "frogspawn", "glow_lichen", "grass", "hanging_roots", "kelp", "kelp_plant", "ladder", "large_fern", "lever", "light", "lightning_rod", "lilac", "lily_of_the_valley", "lily_pad", "moss_carpet", "nether_sprouts", "oak_sign", "oak_wall_sign", "orange_tulip", "oxeye_daisy", "peony", "pink_petals", "pink_tulip", "pitcher_plant", "poppy", "powered_rail", "rail", "red_mushroom", "red_tulip", "redstone_wire", "rose_bush", "sculk_vein", "seagrass", "short_grass", "small_dripleaf", "sniffer_egg", "soul_torch", "spruce_sign", "spruce_wall_sign", "structure_void", "sugar_cane", "sunflower", "sweet_berry_bush", "tall_grass", "tall_seagrass", "torch", "torchflower", "tripwire", "tripwire_hook", "vine", "void_air", "wall_torch", "warped_roots", "white_tulip"}) SKIP.add(s);
        BASE.put("grass_block", new int[]{98,160,60});
        BASE.put("dirt", new int[]{134,96,67});
        BASE.put("coarse_dirt", new int[]{119,85,59});
        BASE.put("rooted_dirt", new int[]{144,103,76});
        BASE.put("podzol", new int[]{110,80,35});
        BASE.put("mycelium", new int[]{111,99,105});
        BASE.put("dirt_path", new int[]{148,122,65});
        BASE.put("farmland", new int[]{110,75,40});
        BASE.put("mud", new int[]{60,57,60});
        BASE.put("clay", new int[]{160,166,179});
        BASE.put("sand", new int[]{219,207,163});
        BASE.put("red_sand", new int[]{190,102,33});
        BASE.put("sandstone", new int[]{216,203,155});
        BASE.put("red_sandstone", new int[]{181,98,30});
        BASE.put("smooth_sandstone", new int[]{223,214,170});
        BASE.put("gravel", new int[]{131,127,126});
        BASE.put("stone", new int[]{125,125,125});
        BASE.put("cobblestone", new int[]{122,122,122});
        BASE.put("mossy_cobblestone", new int[]{105,125,95});
        BASE.put("andesite", new int[]{136,136,137});
        BASE.put("polished_andesite", new int[]{132,135,134});
        BASE.put("diorite", new int[]{188,188,188});
        BASE.put("granite", new int[]{149,103,85});
        BASE.put("deepslate", new int[]{80,80,82});
        BASE.put("tuff", new int[]{108,109,102});
        BASE.put("calcite", new int[]{223,224,220});
        BASE.put("dripstone_block", new int[]{134,107,92});
        BASE.put("basalt", new int[]{80,80,86});
        BASE.put("blackstone", new int[]{42,36,41});
        BASE.put("netherrack", new int[]{97,38,38});
        BASE.put("end_stone", new int[]{219,222,158});
        BASE.put("obsidian", new int[]{15,11,25});
        BASE.put("bedrock", new int[]{85,85,85});
        BASE.put("snow", new int[]{249,254,254});
        BASE.put("snow_block", new int[]{249,254,254});
        BASE.put("powder_snow", new int[]{248,253,253});
        BASE.put("ice", new int[]{145,183,253});
        BASE.put("packed_ice", new int[]{141,180,250});
        BASE.put("blue_ice", new int[]{116,167,253});
        BASE.put("lava", new int[]{207,92,15});
        BASE.put("water", new int[]{49,99,224});
        BASE.put("magma_block", new int[]{142,63,31});
        BASE.put("oak_leaves", new int[]{58,118,38});
        BASE.put("spruce_leaves", new int[]{44,72,44});
        BASE.put("birch_leaves", new int[]{105,145,60});
        BASE.put("jungle_leaves", new int[]{45,130,20});
        BASE.put("acacia_leaves", new int[]{90,140,40});
        BASE.put("dark_oak_leaves", new int[]{45,95,25});
        BASE.put("mangrove_leaves", new int[]{70,125,40});
        BASE.put("cherry_leaves", new int[]{236,168,196});
        BASE.put("azalea_leaves", new int[]{80,120,50});
        BASE.put("flowering_azalea_leaves", new int[]{110,125,80});
        BASE.put("oak_log", new int[]{109,85,50});
        BASE.put("spruce_log", new int[]{58,37,16});
        BASE.put("birch_log", new int[]{216,215,210});
        BASE.put("jungle_log", new int[]{85,67,25});
        BASE.put("acacia_log", new int[]{103,96,86});
        BASE.put("dark_oak_log", new int[]{60,46,26});
        BASE.put("mangrove_log", new int[]{84,66,36});
        BASE.put("cherry_log", new int[]{54,33,44});
        BASE.put("oak_planks", new int[]{162,130,78});
        BASE.put("spruce_planks", new int[]{114,84,48});
        BASE.put("birch_planks", new int[]{192,175,121});
        BASE.put("jungle_planks", new int[]{160,115,80});
        BASE.put("acacia_planks", new int[]{168,90,50});
        BASE.put("dark_oak_planks", new int[]{66,43,20});
        BASE.put("mangrove_planks", new int[]{117,54,48});
        BASE.put("cherry_planks", new int[]{226,178,172});
        BASE.put("bricks", new int[]{150,97,83});
        BASE.put("stone_bricks", new int[]{122,121,122});
        BASE.put("mossy_stone_bricks", new int[]{115,121,105});
        BASE.put("cracked_stone_bricks", new int[]{118,117,118});
        BASE.put("deepslate_bricks", new int[]{70,70,71});
        BASE.put("quartz_block", new int[]{236,230,223});
        BASE.put("smooth_stone", new int[]{158,158,158});
        BASE.put("iron_block", new int[]{220,220,220});
        BASE.put("glass", new int[]{190,225,235});
        BASE.put("terracotta", new int[]{152,94,67});
        BASE.put("hay_block", new int[]{166,139,12});
        BASE.put("bookshelf", new int[]{120,100,60});
        BASE.put("tnt", new int[]{200,60,50});
        BASE.put("sponge", new int[]{195,192,74});
        BASE.put("prismarine", new int[]{99,171,158});
        BASE.put("dark_prismarine", new int[]{51,91,75});
        BASE.put("sea_lantern", new int[]{172,199,190});
        BASE.put("glowstone", new int[]{171,131,84});
        BASE.put("shroomlight", new int[]{240,146,70});
        BASE.put("moss_block", new int[]{89,109,45});
        BASE.put("coal_block", new int[]{16,16,16});
        BASE.put("copper_block", new int[]{192,107,79});
        BASE.put("oxidized_copper", new int[]{82,162,132});
        BASE.put("gold_block", new int[]{246,208,61});
        BASE.put("diamond_block", new int[]{98,237,228});
        BASE.put("emerald_block", new int[]{42,203,87});
        BASE.put("lapis_block", new int[]{31,67,140});
        BASE.put("redstone_block", new int[]{171,27,9});
        BASE.put("pumpkin", new int[]{198,118,24});
        BASE.put("melon", new int[]{111,145,30});
        BASE.put("cactus", new int[]{85,127,43});
        BASE.put("bone_block", new int[]{229,225,207});
        BASE.put("honeycomb_block", new int[]{229,148,29});
        BASE.put("slime_block", new int[]{111,192,91});
        BASE.put("bamboo_block", new int[]{128,144,60});
        BASE.put("crafting_table", new int[]{119,73,42});
        BASE.put("furnace", new int[]{110,110,110});
        BASE.put("iron_bars", new int[]{100,100,100});
        BASE.put("cobweb", new int[]{220,220,220});
        DYE.put("white", new int[]{233,236,236});
        DYE.put("orange", new int[]{240,118,19});
        DYE.put("magenta", new int[]{189,68,179});
        DYE.put("light_blue", new int[]{58,175,217});
        DYE.put("yellow", new int[]{248,197,39});
        DYE.put("lime", new int[]{112,185,25});
        DYE.put("pink", new int[]{237,141,172});
        DYE.put("gray", new int[]{62,68,71});
        DYE.put("light_gray", new int[]{142,142,134});
        DYE.put("cyan", new int[]{21,137,145});
        DYE.put("purple", new int[]{121,42,172});
        DYE.put("blue", new int[]{53,57,157});
        DYE.put("brown", new int[]{114,71,40});
        DYE.put("green", new int[]{84,109,27});
        DYE.put("red", new int[]{160,39,34});
        DYE.put("black", new int[]{20,21,25});
    }

    public static int[] of(String n) {
        int[] c = BASE.get(n);
        if (c != null) return c;
        for (Map.Entry<String, int[]> d : DYE.entrySet()) {
            if (n.startsWith(d.getKey() + "_")) {
                String rest = n.substring(d.getKey().length() + 1);
                for (String k : DYE_KINDS) if (rest.equals(k)) return d.getValue();
            }
        }
        for (String s : SUF) {
            if (n.endsWith(s)) {
                String b = n.substring(0, n.length() - s.length());
                for (String cand : new String[]{b, b + "_planks", b + "_block", b + "s", b.replace("_brick", "_bricks")}) {
                    c = BASE.get(cand);
                    if (c != null) return c;
                }
                c = DYE.get(b);
                if (c != null) return c;
            }
        }
        if (n.endsWith("_planks") || n.endsWith("_log") || n.endsWith("_wood")) return new int[]{130, 100, 60};
        if (n.endsWith("_leaves")) return new int[]{58, 118, 38};
        if (n.endsWith("_ore")) return new int[]{125, 125, 125};
        int h = n.hashCode();
        return new int[]{110 + (h & 31), 110 + ((h >> 5) & 31), 110 + ((h >> 10) & 31)};
    }
}