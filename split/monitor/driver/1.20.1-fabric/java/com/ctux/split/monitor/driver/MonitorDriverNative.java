package com.ctux.split.monitor.driver;

import appeng.api.stacks.GenericStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

final class MonitorDriverNative {
    static void daylight(ServerLevel level) { level.setDayTime(6000); }
    static ItemStack pattern(GenericStack input, GenericStack output) {
        return appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[] {input}, new GenericStack[] {output});
    }
}
