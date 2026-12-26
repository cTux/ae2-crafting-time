package com.ctux.split.monitor.driver;

import appeng.api.stacks.GenericStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

final class MonitorDriverNative {
    static void daylight(ServerLevel level) { level.resetWeatherCycle(); }
    static ItemStack pattern(GenericStack input, GenericStack output) {
        return appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(
                java.util.List.of(input), java.util.List.of(output));
    }
}
