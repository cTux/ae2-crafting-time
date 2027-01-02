package com.ctux.backport.debug;

import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import com.ctux.split.debug.SessionLog;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class DebugMod implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> open(Side.SERVER));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SessionLog.close(Side.SERVER));
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) Client.register();
    }

    private static void open(Side side) {
        FabricLoader loader = FabricLoader.getInstance();
        SessionLog.open(
                side,
                loader.getGameDir(),
                id ->
                        loader.getModContainer(id)
                                .map(m -> m.getMetadata().getVersion().getFriendlyString())
                                .orElse(null));
    }

    private static final class Client {
        static void register() {
            ClientPlayConnectionEvents.JOIN.register(
                    (handler, sender, client) -> open(Side.CLIENT));
            ClientPlayConnectionEvents.DISCONNECT.register(
                    (handler, client) -> SessionLog.close(Side.CLIENT));
        }
    }
}
