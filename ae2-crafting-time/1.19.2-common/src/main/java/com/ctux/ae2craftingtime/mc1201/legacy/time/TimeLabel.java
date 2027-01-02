package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.network.chat.Component;

final class TimeLabel {
    static Component label(long seconds) {
        return seconds < 0
                ? Component.translatable("ae2craftingtime.learning")
                : Component.translatable("ae2craftingtime.seconds", seconds);
    }
}
