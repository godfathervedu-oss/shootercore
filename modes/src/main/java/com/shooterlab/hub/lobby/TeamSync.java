package com.shooterlab.hub.lobby;

import com.shooterlab.hub.SkinNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** server to client: who is on which team (humans and bots). Drives the minimap dots and head markers. */
public record TeamSync(List<UUID> ids, List<Byte> teams) {
    public static void encode(TeamSync m, FriendlyByteBuf b) {
        b.writeVarInt(m.ids.size());
        for (int i = 0; i < m.ids.size(); i++) {
            b.writeUUID(m.ids.get(i));
            b.writeByte(m.teams.get(i));
        }
    }

    public static TeamSync decode(FriendlyByteBuf b) {
        int n = b.readVarInt();
        List<UUID> ids = new ArrayList<>();
        List<Byte> ts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ids.add(b.readUUID());
            ts.add(b.readByte());
        }
        return new TeamSync(ids, ts);
    }

    public static void handle(TeamSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.shooterlab.hub.hud.TeamData.update(m.ids, m.teams)));
        c.setPacketHandled(true);
    }

    public static void send(ServerPlayer p, List<UUID> ids, List<Byte> teams) {
        try {
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new TeamSync(ids, teams));
        } catch (Throwable ignored) {
        }
    }
}
