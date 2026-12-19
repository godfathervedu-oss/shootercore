package com.shooterlab.hub.match;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.entity.EntityPlaceEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Puts the map back after a match. While armed, the ORIGINAL state of every block that changes is remembered (first change
 * wins, block entities with their data). A reset puts them back in batches, then removes loose items, bullets, orbs, falling
 * blocks and TNT. A catch-all Mixin on LevelChunk.setBlockState sees every mod; the Forge events below are the backup.
 * The map library still plays a FRESH COPY of the master map for each new session.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class MapReset {
    private record Saved(BlockState state, CompoundTag be) { }
    private record Job(ServerLevel level, long pos, Saved saved) { }

    private static final Map<ResourceKey<Level>, Map<Long, Saved>> JOURNAL = new HashMap<>();
    private static final int CAP = 800_000;
    private static boolean armed, restoring, overflow;
    private static int count, total;
    private static ArrayDeque<Job> queue = new ArrayDeque<>();

    public static boolean armed() { return armed; }
    public static boolean busy() { return restoring; }
    public static String status() {
        return "reset journal " + (armed ? "ARMED" : "off") + ", " + count + " blocks remembered" + (overflow ? " (FULL: reset will be partial)" : "")
                + (restoring ? ", restoring " + queue.size() + " left" : "");
    }

    public static void arm() { if (!restoring) { JOURNAL.clear(); count = 0; overflow = false; armed = true; } }
    public static void disarm() { armed = false; }

    /** called from the LevelChunk mixin and the events */
    public static void record(LevelChunk chunk, BlockPos pos, BlockState newState) {
        if (!armed || restoring) return;
        if (!(chunk.getLevel() instanceof ServerLevel sl) || !sl.getServer().isSameThread()) return;
        BlockState old = chunk.getBlockState(pos);
        if (old == newState) return;
        Map<Long, Saved> m = JOURNAL.computeIfAbsent(sl.dimension(), k -> new HashMap<>());
        long key = pos.asLong();
        if (m.containsKey(key)) return;
        if (count >= CAP) { overflow = true; return; }
        CompoundTag be = null;
        if (old.hasBlockEntity()) {
            BlockEntity b = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
            if (b != null) be = b.saveWithFullMetadata();
        }
        m.put(key, new Saved(old, be));
        count++;
    }

    private static void recordAt(Level level, BlockPos pos, BlockState newState) {
        if (armed && !level.isClientSide()) record(level.getChunkAt(pos), pos, newState);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!e.isCanceled() && e.getLevel() instanceof Level l) recordAt(l, e.getPos(), Blocks.AIR.defaultBlockState());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(EntityPlaceEvent e) {
        if (!e.isCanceled() && e.getLevel() instanceof Level l) recordAt(l, e.getPos(), e.getPlacedBlock());
    }

    @SubscribeEvent
    public static void onBoom(ExplosionEvent.Detonate e) {
        if (!armed || e.getLevel().isClientSide()) return;
        for (BlockPos p : e.getAffectedBlocks()) recordAt(e.getLevel(), p, Blocks.AIR.defaultBlockState());
    }

    /** start putting the map back (a few thousand blocks per tick) */
    public static void begin(MinecraftServer server) {
        if (restoring) return;
        queue = new ArrayDeque<>();
        for (var en : JOURNAL.entrySet()) {
            ServerLevel l = server.getLevel(en.getKey());
            if (l == null) continue;
            for (var b : en.getValue().entrySet()) queue.add(new Job(l, b.getKey(), b.getValue()));
        }
        JOURNAL.clear();
        count = 0;
        armed = false;
        total = queue.size();
        restoring = true;
        say(server, "Resetting the map (" + total + " blocks)...");
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END || !restoring) return;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (int i = 0; i < 3000 && !queue.isEmpty(); i++) {
            Job j = queue.poll();
            BlockPos p = BlockPos.of(j.pos);
            j.level.setBlock(p, j.saved.state, 2 | 16);
            if (j.saved.be != null) {
                BlockEntity b = j.level.getBlockEntity(p);
                if (b != null) { b.load(j.saved.be.copy()); b.setChanged(); j.level.sendBlockUpdated(p, j.saved.state, j.saved.state, 3); }
            }
        }
        if (!queue.isEmpty()) return;
        for (ServerLevel l : server.getAllLevels()) {
            List<Entity> loose = new ArrayList<>();
            for (Entity en : l.getAllEntities())
                if (en instanceof ItemEntity || en instanceof ExperienceOrb || en instanceof Projectile
                        || en instanceof FallingBlockEntity || en instanceof PrimedTnt) loose.add(en);
            loose.forEach(Entity::discard);
        }
        restoring = false;
        say(server, "Map reset complete.");
    }

    private static void say(MinecraftServer s, String text) {
        s.getPlayerList().broadcastSystemMessage(Component.literal("[map] " + text), false);
    }
}
