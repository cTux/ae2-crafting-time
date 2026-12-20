package com.ctux.split.debug.driver;
final class DebugDriverClientPlatform {
    static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) DebugDriverClient.tick();
                });
    }
    private DebugDriverClientPlatform() { }
}
