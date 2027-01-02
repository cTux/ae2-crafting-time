package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class DebugEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(
                server -> DebugRuntime.server = DebugRuntime.start(Side.SERVER));
        ServerLifecycleEvents.SERVER_STOPPED.register(
                server -> {
                    DebugRuntime.stop(Side.SERVER, DebugRuntime.server);
                    DebugRuntime.server = null;
                });
    }

    static java.nio.file.Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    static java.util.Optional<String> version(String id) {
        return FabricLoader.getInstance()
                .getModContainer(id)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString());
    }
}
