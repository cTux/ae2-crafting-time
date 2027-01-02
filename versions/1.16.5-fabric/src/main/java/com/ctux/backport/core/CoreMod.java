package com.ctux.backport.core;

import net.fabricmc.api.ModInitializer;

public final class CoreMod implements ModInitializer {
    @Override
    public void onInitialize() {
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        Settings.initialize(loader.getConfigDir(), loader.isModLoaded("ae2craftingtime"));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(
                Settings::start);
    }
}
