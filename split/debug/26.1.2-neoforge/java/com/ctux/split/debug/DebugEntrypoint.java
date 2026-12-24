package com.ctux.split.debug;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** NeoForge lifecycle adapter for optional Debug. */
public final class DebugEntrypoint {
    static String modId(StackTraceElement frame) {
        String id = frame.getModuleName();
        return id != null && com.ctux.ae2craftingtime.integration.IntegrationPlatform.version(id) != null
                ? id : null;
    }

    private DebugEntrypoint() { }
    public static void register(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        com.ctux.split.debug.net.DebugContextNetwork.register(event);
    }
    public static void initialize(net.neoforged.bus.api.IEventBus bus) {
        DebugRuntime.register();
        bus.addListener(DebugEntrypoint::register);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
                DebugRuntime.serverTick(event.getServer(), net.neoforged.fml.loading.FMLPaths.GAMEDIR.get()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> DebugRuntime.stopServer());
        if (net.neoforged.fml.loading.FMLLoader.getCurrent().getDist().isClient()) {
            com.ctux.split.debug.client.DebugClientEntrypoint.initialize();
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.GameShuttingDownEvent event) ->
                    DebugRuntime.shutdownClient());
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) ->
                    com.ctux.split.debug.client.DebugClientEntrypoint.tick());
        }
    }
}
