package com.ctux.split.debug.driver;
final class DebugDriverPlatform {
    static boolean loaded(String id) { return net.minecraftforge.fml.ModList.get().isLoaded(id); }
    static String dimension(net.minecraft.server.level.ServerPlayer player) {
        return player.level().dimension().location().toString();
    }
    private DebugDriverPlatform() { }
}
