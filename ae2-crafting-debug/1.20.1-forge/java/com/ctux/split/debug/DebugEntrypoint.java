package com.ctux.split.debug;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

/** Forge lifecycle adapter for optional Debug. */
public final class DebugEntrypoint {
    static String modId(StackTraceElement frame) {
        String id = frame.getModuleName();
        return id != null && com.ctux.ae2craftingtime.integration.IntegrationPlatform.version(id) != null
                ? id : null;
    }

    private DebugEntrypoint() { }
    public static void initialize() {
        DebugRuntime.register();
        com.ctux.split.debug.net.DebugContextNetwork.register();
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END)
                DebugRuntime.serverTick(event.getServer(), net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get());
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> DebugRuntime.stopServer());
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            com.ctux.split.debug.client.DebugClientEntrypoint.initialize();
            MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.GameShuttingDownEvent event) ->
                    DebugRuntime.shutdownClient());
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END)
                    com.ctux.split.debug.client.DebugClientEntrypoint.tick();
            });
        }
    }
}
