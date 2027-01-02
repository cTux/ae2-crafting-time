package com.ctux.ae2craftingtime.testdriver;

import net.minecraft.server.level.ServerPlayer;

final class AtmPlatform {
    static final String WORLD = "ttc-atm7";

    static void message(ServerPlayer player, String text) {
        player.displayClientMessage(new net.minecraft.network.chat.TextComponent(text), false);
    }
}
