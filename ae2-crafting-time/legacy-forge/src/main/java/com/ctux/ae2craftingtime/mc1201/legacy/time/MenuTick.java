package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.server.level.ServerPlayer;

final class MenuTick {
    static void update(ServerPlayer player) {
        if (player.containerMenu instanceof TimedMenu menu) menu.updateCraftingTime();
        if (player.containerMenu instanceof RateMenu menu
                && (menu.outputRates() == OutputRates.INITIAL || player.tickCount % 100 == 0)) {
            menu.refreshRates();
        }
    }
}
