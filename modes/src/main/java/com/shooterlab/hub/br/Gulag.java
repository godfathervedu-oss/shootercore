package com.shooterlab.hub.br;

import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.border.MapBorder;
import com.shooterlab.hub.zone.ZoneManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Warzone gulag. The first time a player would die while the gulag is open (circles 1-3), the death is cancelled and the
 * player goes to a sky arena. Two waiting players fight a 1v1 with a starter pistol. The winner redeploys by parachute
 * with the old inventory back, the loser dies for real. After circle 3 the gulag closes and deaths are final.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class Gulag {
    private static final int Y0 = 235, HALF = 20, FREEZE = 80, MAX_FIGHT = 1800;
    private static final int CLOSE_STAGE = 4;
    private static final Set<UUID> used = new HashSet<>();
    private static final List<UUID> queue = new ArrayList<>();
    private static final Map<UUID, ListTag> stash = new HashMap<>();
    private static UUID fighterA, fighterB;
    private static int fightTicks;
    private static boolean arenaBuilt, wasRunning;
    private static Method isRunning, getMode;
    private static boolean broken;
    private static final Random RNG = new Random();

    private Gulag() {}

    private static boolean warzone() {
        if (broken) return false;
        try {
            if (isRunning == null) {
                Class<?> mm = Class.forName("com.dlt.manager.MatchManager");
                isRunning = mm.getMethod("isRunning");
                getMode = mm.getMethod("getGameMode");
            }
            Object mode = getMode.invoke(null);
            return (Boolean) isRunning.invoke(null) && mode != null && "WARZONE".equals(mode.toString());
        } catch (Throwable t) {
            broken = true;
            return false;
        }
    }

    private static boolean open() {
        return ZoneManager.active() && ZoneManager.stage() < CLOSE_STAGE;
    }

    private static double[] arenaCentre() {
        if (MapBorder.active()) return new double[]{MapBorder.centerX(), MapBorder.centerZ()};
        return new double[]{ZoneManager.circleX(), ZoneManager.circleZ()};
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || !warzone()) return;
        UUID id = sp.getUUID();
        MinecraftServer server = sp.getServer();
        if (id.equals(fighterA) || id.equals(fighterB)) {
            UUID winner = id.equals(fighterA) ? fighterB : fighterA;
            stash.remove(id); // the loser stays dead
            finishFight(server, winner, false);
            return;
        }
        if (used.contains(id) || !open()) return;
        e.setCanceled(true);
        used.add(id);
        sp.setHealth(sp.getMaxHealth());
        stash.put(id, sp.getInventory().save(new ListTag()));
        sp.getInventory().clearContent();
        sp.removeAllEffects();
        sp.setInvulnerable(true);
        ensureArena(server.overworld());
        double[] c = arenaCentre();
        sp.teleportTo(server.overworld(), c[0] + 30, Y0 + 1, c[1], 90f, 0f);
        queue.add(id);
        sp.sendSystemMessage(Component.literal("[Gulag] You are in the gulag. Win the 1v1 to redeploy, lose and you are out."));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        boolean running = warzone();
        if (!running) {
            if (wasRunning) endMatch(server);
            wasRunning = false;
            return;
        }
        wasRunning = true;
        // gulag closed: release everybody still waiting
        if (!open() && fighterA == null) {
            for (UUID id : new ArrayList<>(queue)) {
                queue.remove(id);
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) redeploy(server, p);
            }
            return;
        }
        if (fighterA == null) {
            queue.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
            if (queue.size() >= 2) startFight(server, queue.remove(0), queue.remove(0));
            return;
        }
        ServerPlayer a = server.getPlayerList().getPlayer(fighterA), b = server.getPlayerList().getPlayer(fighterB);
        if (a == null || b == null) {
            finishFight(server, a == null ? fighterB : fighterA, true);
            return;
        }
        fightTicks++;
        double[] c = arenaCentre();
        if (fightTicks <= FREEZE) {
            hold(a, c[0] - 17, c[1], -90f);
            hold(b, c[0] + 17, c[1], 90f);
            String msg = fightTicks < FREEZE ? "GULAG  -  " + ((FREEZE - fightTicks) / 20 + 1) : "FIGHT!";
            a.displayClientMessage(Component.literal(msg), true);
            b.displayClientMessage(Component.literal(msg), true);
        } else if (fightTicks == FREEZE + 1) {
            a.setInvulnerable(false);
            b.setInvulnerable(false);
        }
        if (fightTicks >= MAX_FIGHT) {
            // time up: more health wins, tie is random
            UUID win = a.getHealth() > b.getHealth() ? fighterA : (b.getHealth() > a.getHealth() ? fighterB : (RNG.nextBoolean() ? fighterA : fighterB));
            ServerPlayer loser = win.equals(fighterA) ? b : a;
            stash.remove(loser.getUUID());
            UUID w = win;
            loser.setInvulnerable(false);
            loser.hurt(loser.level().damageSources().genericKill(), 1000f);
            finishFight(server, w, false);
        }
    }

    private static void hold(ServerPlayer p, double x, double z, float yaw) {
        if (p.distanceToSqr(x, Y0 + 1, z) > 0.25) p.teleportTo(p.serverLevel(), x, Y0 + 1, z, yaw, 0f);
        p.setDeltaMovement(0, 0, 0);
        p.hurtMarked = true;
    }

    private static void startFight(MinecraftServer server, UUID a, UUID b) {
        fighterA = a;
        fighterB = b;
        fightTicks = 0;
        for (UUID id : new UUID[]{a, b}) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            p.setHealth(p.getMaxHealth());
            p.setInvulnerable(true);
            run(server, p, "give @s tacz:modern_kinetic_gun{GunId:\"tacz:glock_17\",GunFireMode:\"SEMI\",GunCurrentAmmoCount:17,HasBulletInBarrel:1b} 1",
                    "give @s tacz:ammo{AmmoId:\"tacz:9mm\"} 64");
            p.sendSystemMessage(Component.literal("[Gulag] 1v1 - win to redeploy."));
        }
    }

    private static void finishFight(MinecraftServer server, UUID winner, boolean quit) {
        ServerPlayer w = server.getPlayerList().getPlayer(winner);
        fighterA = fighterB = null;
        fightTicks = 0;
        if (w != null) {
            w.getInventory().clearContent();
            redeploy(server, w);
            w.sendSystemMessage(Component.literal(quit ? "[Gulag] Your opponent left. Redeploying." : "[Gulag] You won! Redeploying."));
        }
    }

    private static void redeploy(MinecraftServer server, ServerPlayer p) {
        ServerLevel level = server.overworld();
        ListTag inv = stash.remove(p.getUUID());
        p.getInventory().clearContent();
        if (inv != null) p.getInventory().load(inv);
        p.setHealth(p.getMaxHealth());
        p.setInvulnerable(false);
        p.removeAllEffects();
        double cx = ZoneManager.circleX(), cz = ZoneManager.circleZ(), r = Math.max(30, ZoneManager.circleR() * 0.8);
        double x = cx, z = cz;
        for (int i = 0; i < 60; i++) {
            double ang = RNG.nextDouble() * Math.PI * 2, d = r * Math.sqrt(RNG.nextDouble());
            int tx = (int) (cx + Math.cos(ang) * d), tz = (int) (cz + Math.sin(ang) * d);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
            if (y > 63 && level.getBlockState(new BlockPos(tx, y - 1, tz)).getFluidState().isEmpty()) {
                x = tx + 0.5;
                z = tz + 0.5;
                break;
            }
        }
        p.teleportTo(level, x, 230, z, p.getYRot(), 0f);
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 40, 0, false, false));
    }

    private static void endMatch(MinecraftServer server) {
        for (UUID id : new ArrayList<>(stash.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                p.getInventory().clearContent();
                p.getInventory().load(stash.get(id));
                p.setInvulnerable(false);
            }
        }
        stash.clear();
        queue.clear();
        used.clear();
        fighterA = fighterB = null;
        arenaBuilt = false;
    }

    private static void run(MinecraftServer server, ServerPlayer p, String... cmds) {
        for (String c : cmds) {
            try {
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), c);
            } catch (Throwable t) {
                ShooterHub.LOGGER.warn("gulag command failed: {}", c, t);
            }
        }
    }

    private static void ensureArena(ServerLevel level) {
        if (arenaBuilt) return;
        arenaBuilt = true;
        double[] c = arenaCentre();
        int cx = (int) c[0], cz = (int) c[1];
        BlockState floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState cover = Blocks.STONE_BRICKS.defaultBlockState(), light = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState barrier = Blocks.BARRIER.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -HALF - 1; x <= HALF + 1; x++) {
            for (int z = -HALF - 1; z <= HALF + 1; z++) {
                boolean edge = Math.abs(x) == HALF + 1 || Math.abs(z) == HALF + 1;
                set(level, cx + x, Y0, cz + z, edge ? wall : ((x + z) % 7 == 0 && !edge ? light : floor));
                for (int y = 1; y <= 12; y++) set(level, cx + x, Y0 + y, cz + z, edge ? (y <= 8 ? wall : barrier) : air);
                set(level, cx + x, Y0 + 13, cz + z, barrier);
            }
        }
        int[][] pillars = {{-8, -8}, {-8, 8}, {8, -8}, {8, 8}, {0, -10}, {0, 10}, {-3, 0}, {3, 0}, {-12, 0}, {12, 0}};
        for (int[] p : pillars) for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) for (int y = 1; y <= 4; y++) {
            if (Math.abs(p[0]) >= 12 && y > 2) continue;
            set(level, cx + p[0] + dx - 1, Y0 + y, cz + p[1] + dz - 1, cover);
        }
        // waiting room
        for (int x = 26; x <= 34; x++) {
            for (int z = -4; z <= 4; z++) {
                set(level, cx + x, Y0, cz + z, floor);
                for (int y = 1; y <= 5; y++) set(level, cx + x, Y0 + y, cz + z, (x == 26 || x == 34 || Math.abs(z) == 4) ? Blocks.GLASS.defaultBlockState() : air);
                set(level, cx + x, Y0 + 6, cz + z, barrier);
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, y, z), s, 2);
    }
}
