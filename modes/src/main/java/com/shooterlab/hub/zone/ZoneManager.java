package com.shooterlab.hub.zone;

import com.shooterlab.hub.SkinNet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Server side circle zone: waits, shrinks to a new smaller circle inside the old one, hurts players outside. */
@Mod.EventBusSubscriber(modid = com.shooterlab.hub.ShooterHub.MODID)
public final class ZoneManager {
    public static final int IDLE = 0, WAIT = 1, SHRINK = 2, DONE = 3;

    private static int phase = IDLE;
    private static ResourceKey<Level> dim;
    private static double cx, cz, r;        // current circle
    private static double fx, fz, fr;       // circle at the start of the shrink
    private static double tx, tz, tr;       // next circle
    private static int stage;               // target stage index
    private static int ticksLeft, ticksTotal;
    private static double startRadius;
    private static ZoneConfig cfg;
    private static final RandomSource RND = RandomSource.create();

    private ZoneManager() {}

    public static int stage() { return stage; }
    public static double circleX() { return cx; }
    public static double circleZ() { return cz; }
    public static double circleR() { return r; }

    public static boolean active() {
        return phase != IDLE;
    }

    public static void start(ServerLevel level, double x, double z, double radius) {
        cfg = ZoneConfig.load();
        dim = level.dimension();
        startRadius = radius;
        cx = x;
        cz = z;
        r = radius;
        stage = 1;
        beginWait();
        broadcast(level.getServer());
    }

    public static void stop(MinecraftServer server) {
        phase = IDLE;
        broadcast(server);
    }

    /** jump to the next phase (admin/testing) */
    public static void skip(MinecraftServer server) {
        if (phase == WAIT) beginShrink();
        else if (phase == SHRINK) ticksLeft = 1;
        broadcast(server);
    }

    public static String info() {
        if (phase == IDLE) return "zone idle";
        String[] names = {"idle", "waiting", "shrinking", "final"};
        return String.format("zone %s stage %d/%d centre %.0f,%.0f radius %.0f -> %.0f, %ds left",
                names[phase], stage, cfg.stages.size() - 1, cx, cz, r, tr, ticksLeft / 20);
    }

    private static ZoneConfig.Stage st() {
        return cfg.stages.get(Math.min(stage, cfg.stages.size() - 1));
    }

    private static void beginWait() {
        phase = WAIT;
        ZoneConfig.Stage s = st();
        ticksTotal = ticksLeft = Math.max(1, s.waitSeconds * 20);
        tr = startRadius * s.radiusFraction;
        double maxOff = Math.max(0, r - tr) * cfg.centreDriftFactor;
        double ang = RND.nextDouble() * Math.PI * 2;
        double dist = maxOff * Math.sqrt(RND.nextDouble());
        tx = cx + Math.cos(ang) * dist;
        tz = cz + Math.sin(ang) * dist;
    }

    private static void beginShrink() {
        phase = SHRINK;
        fx = cx;
        fz = cz;
        fr = r;
        ticksTotal = ticksLeft = Math.max(1, st().shrinkSeconds * 20);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || phase == IDLE || phase == DONE) return;
        MinecraftServer server = e.getServer();
        ticksLeft--;
        if (phase == SHRINK) {
            double t = ZoneMath.ease(1.0 - (double) ticksLeft / ticksTotal);
            cx = ZoneMath.lerp(fx, tx, t);
            cz = ZoneMath.lerp(fz, tz, t);
            r = ZoneMath.lerp(fr, tr, t);
        }
        if (ticksLeft <= 0) {
            if (phase == WAIT) {
                beginShrink();
            } else {
                cx = tx;
                cz = tz;
                r = tr;
                stage++;
                if (stage >= cfg.stages.size()) {
                    phase = DONE;
                    ticksLeft = 0;
                } else {
                    beginWait();
                }
            }
            broadcast(server);
        }
        long gt = server.overworld().getGameTime();
        if (gt % 20 == 0) {
            damage(server);
            broadcast(server);
        }
    }

    private static void damage(MinecraftServer server) {
        ServerLevel level = server.getLevel(dim);
        if (level == null) return;
        float dps = st().damagePerSecond;
        if (dps <= 0) return;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz;
            if (dx * dx + dz * dz > r * r) {
                p.hurt(level.damageSources().magic(), dps);
            }
        }
    }

    private static void broadcast(MinecraftServer server) {
        SkinNet.CHANNEL.send(PacketDistributor.ALL.noArg(), new ZoneSync(phase, dim == null ? "" : dim.location().toString(),
                stage, cfg == null ? 0 : cfg.stages.size() - 1, cx, cz, r, fx, fz, fr, tx, tz, tr, ticksLeft, ticksTotal,
                cfg == null ? 0f : st().damagePerSecond));
    }
}
