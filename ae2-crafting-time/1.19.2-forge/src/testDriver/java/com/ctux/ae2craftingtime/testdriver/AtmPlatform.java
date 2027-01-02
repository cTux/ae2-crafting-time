package com.ctux.ae2craftingtime.testdriver;

import net.minecraft.server.level.ServerPlayer;

final class AtmPlatform {
    static final String WORLD = "ttc-atm8";

    static void message(ServerPlayer player, String text) {
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(text));
    }
}
