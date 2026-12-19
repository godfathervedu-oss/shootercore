package com.shooterlab.hub.zone;

import com.shooterlab.hub.SkinNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** server to client: complete zone state. The client runs the timer itself and is corrected every second. */
public record ZoneSync(int phase, String dim, int stage, int stageCount,
                       double cx, double cz, double r, double fx, double fz, double fr,
                       double tx, double tz, double tr, int ticksLeft, int ticksTotal, float dps) {

    public static void encode(ZoneSync m, FriendlyByteBuf b) {
        b.writeByte(m.phase);
        b.writeUtf(m.dim, 100);
        b.writeVarInt(m.stage);
        b.writeVarInt(m.stageCount);
        b.writeDouble(m.cx); b.writeDouble(m.cz); b.writeDouble(m.r);
        b.writeDouble(m.fx); b.writeDouble(m.fz); b.writeDouble(m.fr);
        b.writeDouble(m.tx); b.writeDouble(m.tz); b.writeDouble(m.tr);
        b.writeVarInt(m.ticksLeft);
        b.writeVarInt(m.ticksTotal);
        b.writeFloat(m.dps);
    }

    public static ZoneSync decode(FriendlyByteBuf b) {
        return new ZoneSync(b.readByte(), b.readUtf(100), b.readVarInt(), b.readVarInt(),
                b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt(), b.readVarInt(), b.readFloat());
    }

    public static void handle(ZoneSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ZoneClient.receive(m)));
        c.setPacketHandled(true);
    }
}
