package com.ctux.monitor;

final class MonitorClient {
    static void register(net.minecraftforge.eventbus.api.IEventBus bus) {
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) ->
                event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(MonitorMod.menu(), MonitorScreen::new)));
    }
}
