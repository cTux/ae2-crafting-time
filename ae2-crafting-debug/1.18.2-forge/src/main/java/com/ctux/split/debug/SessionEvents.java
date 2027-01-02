package com.ctux.split.debug;

import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;

final class SessionEvents {
    static void register(Runnable login, Runnable logout) {
        MinecraftForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggedInEvent event) -> login.run());
        MinecraftForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggedOutEvent event) -> logout.run());
    }
}
