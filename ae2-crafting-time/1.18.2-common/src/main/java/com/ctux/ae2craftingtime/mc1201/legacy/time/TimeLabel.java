package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.network.chat.Component;

final class TimeLabel {
    static Component label(long seconds) {
        return seconds < 0
                ? new net.minecraft.network.chat.TranslatableComponent("ae2craftingtime.learning")
                : new net.minecraft.network.chat.TranslatableComponent(
                        "ae2craftingtime.seconds", seconds);
    }
}
