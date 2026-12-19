package com.ctux.split.core.net;

import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.mc1201.CoreSettingsDelivery;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;

/** Fabric server packet receiver; no client API is referenced here. */
public final class CoreSettingsFabricNetwork {
    public static final ResourceLocation TO_SERVER = new ResourceLocation("ae2craftingcore", "settings_request_update_v1");
    public static final ResourceLocation TO_CLIENT = new ResourceLocation("ae2craftingcore", "settings_snapshot_v1");
    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(TO_SERVER, (server, player, handler, buffer, responder) -> {
            byte[] bytes = buffer.readByteArray(CoreSettingsWire.MAX_BYTES);
            server.execute(() -> ServerOptionsRuntime.coreMessage(player, bytes));
        });
        CoreSettingsDelivery.install((player, bytes) -> {
            if (ServerPlayNetworking.canSend(player, TO_CLIENT)) {
                var buffer = PacketByteBufs.create();
                buffer.writeByteArray(bytes);
                ServerPlayNetworking.send(player, TO_CLIENT, buffer);
            }
        });
    }
    private CoreSettingsFabricNetwork() { }
}
