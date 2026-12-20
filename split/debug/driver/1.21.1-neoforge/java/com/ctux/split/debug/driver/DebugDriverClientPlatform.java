package com.ctux.split.debug.driver;
final class DebugDriverClientPlatform {
    static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> DebugDriverClient.tick());
    }
    private DebugDriverClientPlatform() { }
}
