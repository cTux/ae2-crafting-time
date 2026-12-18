package com.ctux.monitor;

public final class MonitorClient implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(MonitorMod.menu(), MonitorScreen::new);
    }
}
