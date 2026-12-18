package com.ctux.monitor;

final class MonitorClient {
    static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
                event.register(MonitorMod.menu(), MonitorScreen::new));
    }
}
