package com.shooterlab.hub.lobby;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** client to server: the player picked class number idx. */
public record PickChoose(int idx) {
    public static void encode(PickChoose m, FriendlyByteBuf b) {
        b.writeVarInt(m.idx);
    }

    public static PickChoose decode(FriendlyByteBuf b) {
        return new PickChoose(b.readVarInt());
    }

    public static void handle(PickChoose m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null) Lobby.pick(p, m.idx);
        });
        c.setPacketHandled(true);
    }
}
