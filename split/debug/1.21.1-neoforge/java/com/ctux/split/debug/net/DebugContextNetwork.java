package com.ctux.split.debug.net;

import com.ctux.ae2craftingtime.core.DebugHub;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Independent optional diagnostic channel; no gameplay packet changes. */
public final class DebugContextNetwork {
    public record Context(String token, long session, long sequence) implements CustomPacketPayload {
        public static final Type<Context> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                "ae2craftingdebug", "context_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Context> CODEC = StreamCodec.ofMember(
                Context::encode, Context::decode);
        @Override public Type<Context> type() { return TYPE; }
        public static void encode(Context packet, FriendlyByteBuf buffer) {
            buffer.writeUtf(packet.token, 32);
            buffer.writeLong(packet.session);
            buffer.writeLong(packet.sequence);
        }
        public static Context decode(FriendlyByteBuf buffer) {
            return new Context(buffer.readUtf(32), buffer.readLong(), buffer.readLong());
        }
        public static void handle(Context packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
                if (listener != null && listener.getConnection() == context.connection())
                    DebugHub.receiveContext(context.connection(), packet.token(), packet.session(), packet.sequence());
            });
        }
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Context.TYPE, Context.CODEC, Context::handle);
    }
    public static void send(ServerPlayer player, String token, long session, long sequence) {
        if (NetworkRegistry.hasChannel(player.connection, Context.TYPE.id()))
            PacketDistributor.sendToPlayer(player, new Context(token, session, sequence));
    }
    private DebugContextNetwork() { }
}
