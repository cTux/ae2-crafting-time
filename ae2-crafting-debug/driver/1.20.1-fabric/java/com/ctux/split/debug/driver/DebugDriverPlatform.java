package com.ctux.split.debug.driver;
final class DebugDriverPlatform {
    static boolean loaded(String id) { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(id); }
    static String dimension(net.minecraft.server.level.ServerPlayer player) {
        return player.level().dimension().location().toString();
    }
    private DebugDriverPlatform() { }
}
