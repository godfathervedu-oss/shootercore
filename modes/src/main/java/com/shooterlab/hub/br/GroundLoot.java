package com.shooterlab.hub.br;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Warzone ground loot and buy stations. Weapons, ammo, cash, armor plates and field items lie around every point of
 * interest (more in bigger towns); buy stations (CodArmor shop blocks) stand in the biggest towns. Everything is
 * removed again when the match ends.
 */
public final class GroundLoot {
    private static final Random RNG = new Random();
    private static final List<UUID> items = new ArrayList<>();
    private static final List<BlockPos> shops = new ArrayList<>();
    private static List<Object[]> guns;   // {ResourceLocation gunId, ResourceLocation ammoId}

    private GroundLoot() {}

    private static Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
    }

    @SuppressWarnings("unchecked")
    private static void loadGuns() {
        guns = new ArrayList<>();
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            Set<Map.Entry<ResourceLocation, Object>> all = (Set<Map.Entry<ResourceLocation, Object>>) api.getMethod("getAllCommonGunIndex").invoke(null);
            for (Map.Entry<ResourceLocation, Object> e : all) {
                Object data = e.getValue().getClass().getMethod("getGunData").invoke(e.getValue());
                ResourceLocation ammo = (ResourceLocation) data.getClass().getMethod("getAmmoId").invoke(data);
                guns.add(new Object[]{e.getKey(), ammo});
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("ground loot: gun list unavailable, using defaults", t);
        }
        if (guns.isEmpty()) {
            guns.add(new Object[]{new ResourceLocation("tacz", "glock_17"), new ResourceLocation("tacz", "9mm")});
            guns.add(new Object[]{new ResourceLocation("tacz", "ak47"), new ResourceLocation("tacz", "762x39")});
            guns.add(new Object[]{new ResourceLocation("tacz", "m4a1"), new ResourceLocation("tacz", "556x45")});
        }
    }

    private static ItemStack gun(Object[] g) {
        ItemStack st = new ItemStack(item("tacz:modern_kinetic_gun"));
        if (st.isEmpty()) return st;
        CompoundTag tag = st.getOrCreateTag();
        tag.putString("GunId", g[0].toString());
        tag.putString("GunFireMode", "AUTO");
        tag.putInt("GunCurrentAmmoCount", 20);
        tag.putBoolean("HasBulletInBarrel", true);
        return st;
    }

    private static ItemStack ammo(Object[] g, int n) {
        ItemStack st = new ItemStack(item("tacz:ammo"), n);
        if (st.isEmpty()) return st;
        st.getOrCreateTag().putString("AmmoId", g[1].toString());
        return st;
    }

    private static ItemStack roll() {
        int r = RNG.nextInt(100);
        Object[] g = guns.get(RNG.nextInt(guns.size()));
        if (r < 22) return gun(g);
        if (r < 50) return ammo(g, 30 + RNG.nextInt(61));
        if (r < 72) {
            String[] cash = {"codmod:cash_low", "codmod:cash_low", "codmod:cash_medium", "codmod:cash_large"};
            return new ItemStack(item(cash[RNG.nextInt(cash.length)]));
        }
        if (r < 84) return new ItemStack(item("codmod:armor_plate"));
        if (r < 92) return new ItemStack(item("codmod:stim"));
        if (r < 96) return new ItemStack(item("codmod:self_revive"));
        return new ItemStack(item("codmod:throwing_knife"), 2);
    }

    public static void scatter(ServerLevel level, List<int[]> pois) {
        if (guns == null) loadGuns();
        int total = 0;
        for (int[] p : pois) {
            int n = Math.min(70, p[4] * 4);
            for (int i = 0; i < n && items.size() < 600; i++) {
                int x = p[0] + RNG.nextInt(Math.max(1, p[1] - p[0])), z = p[2] + RNG.nextInt(Math.max(1, p[3] - p[2]));
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y <= 62 || !level.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty()) continue;
                ItemStack st = roll();
                if (st.isEmpty()) continue;
                ItemEntity ie = new ItemEntity(level, x + 0.5, y + 0.25, z + 0.5, st);
                ie.setDeltaMovement(0, 0, 0);
                ie.setUnlimitedLifetime();
                level.addFreshEntity(ie);
                items.add(ie.getUUID());
                total++;
            }
        }
        ShooterHub.LOGGER.info("ground loot: {} items", total);
    }

    public static void placeShops(ServerLevel level, List<int[]> pois) {
        Block shop = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("codmod", "shop"));
        if (shop == null || shop == Blocks.AIR) return;
        List<int[]> sorted = new ArrayList<>(pois);
        sorted.sort((a, b) -> Integer.compare(b[4], a[4]));
        for (int i = 0; i < Math.min(8, sorted.size()); i++) {
            int[] p = sorted.get(i);
            for (int tries = 0; tries < 30; tries++) {
                int x = (p[0] + p[1]) / 2 + RNG.nextInt(61) - 30, z = (p[2] + p[3]) / 2 + RNG.nextInt(61) - 30;
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (y > 62 && level.getBlockState(pos.below()).getFluidState().isEmpty() && level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, shop.defaultBlockState(), 3);
                    shops.add(pos);
                    break;
                }
            }
        }
        ShooterHub.LOGGER.info("buy stations placed: {}", shops.size());
    }

    public static void cleanup(ServerLevel level) {
        for (UUID id : items) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        items.clear();
        for (BlockPos p : shops) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        shops.clear();
    }
}
