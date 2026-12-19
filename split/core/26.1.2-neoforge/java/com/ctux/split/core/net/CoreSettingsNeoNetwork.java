package com.ctux.split.core.net;

import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.mc1201.CoreSettingsDelivery;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** NeoForge's optional Core capability, independent of Time's packet version. */
public final class CoreSettingsNeoNetwork {
    public record ToServer(byte[] bytes) implements CustomPacketPayload {
        public static final Type<ToServer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
                "ae2craftingcore", "settings_request_update_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToServer> CODEC = StreamCodec.ofMember(
                ToServer::encode, ToServer::decode);
        @Override public Type<ToServer> type() { return TYPE; }
        public static void encode(ToServer packet, FriendlyByteBuf buffer) { buffer.writeByteArray(packet.bytes); }
        public static ToServer decode(FriendlyByteBuf buffer) {
            return new ToServer(buffer.readByteArray(CoreSettingsWire.MAX_BYTES));
        }
        public static void handle(ToServer packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player)
                    ServerOptionsRuntime.coreMessage(player, packet.bytes);
            });
        }
    }
    public record ToClient(byte[] bytes) implements CustomPacketPayload {
        public static final Type<ToClient> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
                "ae2craftingcore", "settings_snapshot_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToClient> CODEC = StreamCodec.ofMember(
                ToClient::encode, ToClient::decode);
        @Override public Type<ToClient> type() { return TYPE; }
        public static void encode(ToClient packet, FriendlyByteBuf buffer) { buffer.writeByteArray(packet.bytes); }
        public static ToClient decode(FriendlyByteBuf buffer) {
            return new ToClient(buffer.readByteArray(CoreSettingsWire.MAX_BYTES));
        }
        public static void handle(ToClient packet, IPayloadContext context) {
            context.enqueueWork(() -> com.ctux.split.core.client.CoreClientSettings.receiveFrom(
                    context.connection(), packet.bytes));
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(ToServer.TYPE, ToServer.CODEC, ToServer::handle);
        registrar.playToClient(ToClient.TYPE, ToClient.CODEC, ToClient::handle);
    }
    public static void install() {
        CoreSettingsDelivery.install((player, bytes) -> {
            if (NetworkRegistry.hasChannel(player.connection, ToClient.TYPE.id()))
                PacketDistributor.sendToPlayer(player, new ToClient(bytes));
        });
    }
    public static boolean canSend() {
        var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
        return listener != null && NetworkRegistry.hasChannel(listener, ToServer.TYPE.id());
    }
    public static void send(byte[] bytes) {
        if (canSend()) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new ToServer(bytes));
    }
    private CoreSettingsNeoNetwork() { }
}
