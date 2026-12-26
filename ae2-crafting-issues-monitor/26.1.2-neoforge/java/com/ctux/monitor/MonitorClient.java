package com.ctux.monitor;

final class MonitorClient {
    static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
                event.register(MonitorMod.menu(), MonitorScreen::new));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> {
                    if (net.minecraft.client.Minecraft.getInstance().level == null)
                        MonitorHighlightClient.clear();
                });
    }
}
