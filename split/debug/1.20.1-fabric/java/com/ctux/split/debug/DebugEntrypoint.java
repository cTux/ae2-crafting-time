package com.ctux.split.debug;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric lifecycle adapter for optional Debug. */
public final class DebugEntrypoint {
    static String modId(StackTraceElement frame) {
        String name = frame.getClassName();
        if (!name.matches("[A-Za-z0-9_$]+(\\.[A-Za-z0-9_$]+)*")) return null;
        String path = name.replace('.', '/') + ".class";
        var owners = FabricLoader.getInstance().getAllMods().stream()
                .filter(mod -> mod.findPath(path).isPresent()).limit(2).toList();
        return owners.size() == 1 ? owners.get(0).getMetadata().getId() : null;
    }

    private DebugEntrypoint() { }
    public static void initialize() {
        DebugRuntime.register();
        ServerTickEvents.END_SERVER_TICK.register(server ->
                DebugRuntime.serverTick(server, FabricLoader.getInstance().getGameDir()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DebugRuntime.stopServer());
    }
}
