package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import com.ctux.split.debug.client.CraftingScreens;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class SessionEvents implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> {
                    close();
                    DebugRuntime.client = DebugRuntime.start(Side.CLIENT);
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> close());
        ClientTickEvents.END_CLIENT_TICK.register(client -> CraftingScreens.observe());
    }

    private static void close() {
        DebugRuntime.stop(Side.CLIENT, DebugRuntime.client);
        DebugRuntime.client = null;
    }
}
