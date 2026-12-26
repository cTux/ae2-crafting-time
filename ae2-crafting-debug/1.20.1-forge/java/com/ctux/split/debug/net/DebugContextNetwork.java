package com.ctux.split.debug.net;

import com.ctux.ae2craftingtime.core.DebugHub;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Independent optional diagnostic channel; no gameplay packet changes. */
@SuppressWarnings({"deprecation", "removal"})
public final class DebugContextNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ae2craftingdebug", "context_v1"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION::equals), NetworkRegistry.acceptMissingOr(VERSION::equals));
    public record Context(String token, long session, long sequence) { }

    public static void register() {
        CHANNEL.registerMessage(0, Context.class, (packet, buffer) -> {
            buffer.writeUtf(packet.token, 32);
            buffer.writeLong(packet.session);
            buffer.writeLong(packet.sequence);
        }, buffer -> new Context(buffer.readUtf(32), buffer.readLong(), buffer.readLong()),
                DebugContextNetwork::receive, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void receive(Context packet, Supplier<NetworkEvent.Context> supplied) {
        var context = supplied.get();
        var connection = context.getNetworkManager();
        context.enqueueWork(() -> {
            var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (listener != null && listener.getConnection() == connection)
                DebugHub.receiveContext(connection, packet.token(), packet.session(), packet.sequence());
        });
        context.setPacketHandled(true);
    }

    public static void send(ServerPlayer player, String token, long session, long sequence) {
        if (CHANNEL.isRemotePresent(player.connection.connection))
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Context(token, session, sequence));
    }
    private DebugContextNetwork() { }
}
