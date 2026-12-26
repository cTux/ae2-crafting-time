package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.split.core.net.CoreSettingsFabricNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override public void onInitializeClient() {
        CoreClientSettings.initialize(FabricLoader.getInstance().getConfigDir(), bytes -> {
            if (!ClientPlayNetworking.canSend(CoreSettingsFabricNetwork.TO_SERVER)) return;
            var buffer = PacketByteBufs.create();
            buffer.writeByteArray(bytes);
            ClientPlayNetworking.send(CoreSettingsFabricNetwork.TO_SERVER, buffer);
        }, () -> ClientPlayNetworking.canSend(CoreSettingsFabricNetwork.TO_SERVER));
        ClientPlayNetworking.registerGlobalReceiver(CoreSettingsFabricNetwork.TO_CLIENT,
                (client, handler, buffer, sender) -> {
                    byte[] bytes = buffer.readByteArray(CoreSettingsWire.MAX_BYTES);
                    var connection = handler.getConnection();
                    client.execute(() -> {
                        if (client.getConnection() != null && client.getConnection().getConnection() == connection)
                            CoreClientSettings.receive(bytes);
                    });
                });
        ClientTickEvents.END_CLIENT_TICK.register(client -> CoreClientSettings.tick());
    }
}
