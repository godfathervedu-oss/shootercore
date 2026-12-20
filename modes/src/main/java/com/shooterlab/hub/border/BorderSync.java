package com.shooterlab.hub.border;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record BorderSync(boolean on, int minX, int minZ, int maxX, int maxZ, String name) {
    public static void encode(BorderSync m, FriendlyByteBuf b) {
        b.writeBoolean(m.on); b.writeInt(m.minX); b.writeInt(m.minZ); b.writeInt(m.maxX); b.writeInt(m.maxZ); b.writeUtf(m.name == null ? "" : m.name, 100);
    }

    public static BorderSync decode(FriendlyByteBuf b) {
        return new BorderSync(b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readUtf(100));
    }

    public static void handle(BorderSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BorderClient.receive(m)));
        c.setPacketHandled(true);
    }
}
