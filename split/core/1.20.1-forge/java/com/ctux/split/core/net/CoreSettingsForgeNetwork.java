package com.ctux.split.core.net;

import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.mc1201.CoreSettingsDelivery;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Optional Forge channel: no snapshot is sent until the client requests one. */
@SuppressWarnings({"deprecation", "removal"})
public final class CoreSettingsForgeNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ae2craftingcore", "settings"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION::equals), NetworkRegistry.acceptMissingOr(VERSION::equals));
    public record ToServer(byte[] bytes) { }
    public record ToClient(byte[] bytes) { }

    public static void register() {
        CHANNEL.registerMessage(0, ToServer.class, (packet, buffer) -> buffer.writeByteArray(packet.bytes),
                buffer -> new ToServer(buffer.readByteArray(CoreSettingsWire.MAX_BYTES)),
                CoreSettingsForgeNetwork::receiveServer, java.util.Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, ToClient.class, (packet, buffer) -> buffer.writeByteArray(packet.bytes),
                buffer -> new ToClient(buffer.readByteArray(CoreSettingsWire.MAX_BYTES)),
                CoreSettingsForgeNetwork::receiveClient, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CoreSettingsDelivery.install((player, bytes) -> {
            if (CHANNEL.isRemotePresent(player.connection.connection))
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ToClient(bytes));
        });
    }

    private static void receiveServer(ToServer packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            var sender = context.getSender();
            if (sender != null) ServerOptionsRuntime.coreMessage(sender, packet.bytes());
        });
        context.setPacketHandled(true);
    }
    private static void receiveClient(ToClient packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> com.ctux.split.core.client.CoreClientSettings.receiveFrom(
                context.getNetworkManager(), packet.bytes()));
        context.setPacketHandled(true);
    }
    public static boolean canSend() {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        return connection != null && CHANNEL.isRemotePresent(connection.getConnection());
    }
    public static void send(byte[] bytes) { CHANNEL.sendToServer(new ToServer(bytes)); }
    private CoreSettingsForgeNetwork() { }
}
