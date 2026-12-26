package com.ctux.split.debug.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override public void onInitializeClient() {
        DebugClientEntrypoint.initialize();
        com.ctux.split.debug.net.DebugContextNetwork.registerClient();
        ClientTickEvents.END_CLIENT_TICK.register(client -> DebugClientEntrypoint.tick());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING
                .register(client -> com.ctux.split.debug.DebugRuntime.shutdownClient());
    }
}
