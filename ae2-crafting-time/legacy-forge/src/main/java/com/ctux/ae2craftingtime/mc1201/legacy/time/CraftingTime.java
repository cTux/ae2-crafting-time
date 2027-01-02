package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("ae2craftingtime")
public final class CraftingTime {
    public CraftingTime() {
        MinecraftForge.EVENT_BUS.addListener(CraftingTime::tick);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.START && event.player instanceof ServerPlayer player) {
            if (player.containerMenu instanceof TimedMenu menu) menu.updateCraftingTime();
            if (player.containerMenu instanceof RateMenu menu
                    && (menu.outputRates() == OutputRates.INITIAL || player.tickCount % 100 == 0)) {
                menu.refreshRates();
            }
        }
    }
}
