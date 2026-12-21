package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.SkinNet;
import com.shooterlab.hub.loadout.ClassStore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** client to server: the 10 custom classes (json). The server writes them into the mwloadout classes. */
public record ClassesSync(String json) {
    public static void encode(ClassesSync m, FriendlyByteBuf b) {
        b.writeUtf(m.json, 32000);
    }

    public static ClassesSync decode(FriendlyByteBuf b) {
        return new ClassesSync(b.readUtf(32000));
    }

    public static void handle(ClassesSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            if (c.getSender() != null) ServerClasses.apply(c.getSender(), m.json);
        });
        c.setPacketHandled(true);
    }

    /** call on the client */
    public static void pushFromClient() {
        try {
            if (Minecraft.getInstance().getConnection() == null) return;
            SkinNet.CHANNEL.sendToServer(new ClassesSync(ClassStore.json()));
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("class sync skipped", t);
        }
    }

    @Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
    public static final class Login {
        @SubscribeEvent
        public static void onLogin(ClientPlayerNetworkEvent.LoggingIn e) {
            pushFromClient();
        }
    }
}
