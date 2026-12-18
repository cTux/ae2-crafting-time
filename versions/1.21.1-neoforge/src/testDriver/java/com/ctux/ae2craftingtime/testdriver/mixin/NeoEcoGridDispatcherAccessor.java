package com.ctux.ae2craftingtime.testdriver.mixin;

import cn.dancingsnow.neoecoae.grid.crafting.execution.dispatch.ECOCraftingFastPathDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic", remap = false)
public interface NeoEcoGridDispatcherAccessor {
    @Accessor("fastPathDispatcher")
    ECOCraftingFastPathDispatcher ae2craftingtime_test_driver$dispatcher();
}
