package com.ctux.split.debug;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric lifecycle adapter for optional Debug. */
public final class DebugEntrypoint {
    private DebugEntrypoint() { }
    public static void initialize() {
        DebugRuntime.register();
        ServerTickEvents.END_SERVER_TICK.register(server ->
                DebugRuntime.serverTick(server, FabricLoader.getInstance().getGameDir()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DebugRuntime.stopServer());
    }
}
