package com.ctux.split.debug.net;

import com.ctux.ae2craftingtime.core.DebugHub;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Independent optional diagnostic channel; no gameplay packet changes. */
public final class DebugContextNetwork {
    private static final ResourceLocation ID = new ResourceLocation("ae2craftingdebug", "context_v1");
    public static void registerServer() { }
    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(ID, (client, handler, buffer, sender) -> {
            String token = buffer.readUtf(32);
            long session = buffer.readLong();
            long sequence = buffer.readLong();
            var connection = handler.getConnection();
            client.execute(() -> {
                if (client.getConnection() != null && client.getConnection().getConnection() == connection)
                    DebugHub.receiveContext(connection, token, session, sequence);
            });
        });
    }
    public static void send(ServerPlayer player, String token, long session, long sequence) {
        if (!ServerPlayNetworking.canSend(player, ID)) return;
        var buffer = PacketByteBufs.create();
        buffer.writeUtf(token, 32);
        buffer.writeLong(session);
        buffer.writeLong(sequence);
        ServerPlayNetworking.send(player, ID, buffer);
    }
    private DebugContextNetwork() { }
}
