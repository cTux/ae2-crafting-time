package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public final class FabricTime implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerTickEvents.START_SERVER_TICK.register(
                server -> server.getPlayerList().getPlayers().forEach(MenuTick::update));
    }
}
