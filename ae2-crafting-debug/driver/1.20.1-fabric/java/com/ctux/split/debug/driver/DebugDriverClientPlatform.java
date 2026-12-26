package com.ctux.split.debug.driver;
final class DebugDriverClientPlatform {
    static void register() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
                client -> DebugDriverClient.tick());
    }
    private DebugDriverClientPlatform() { }
}
