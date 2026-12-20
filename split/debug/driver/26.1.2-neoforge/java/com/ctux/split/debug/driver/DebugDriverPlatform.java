package com.ctux.split.debug.driver;
final class DebugDriverPlatform {
    static boolean loaded(String id) { return net.neoforged.fml.ModList.get().isLoaded(id); }
    static String dimension(net.minecraft.server.level.ServerPlayer player) {
        return player.level().dimension().identifier().toString();
    }
    private DebugDriverPlatform() { }
}
