package com.ctux.backport.time.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.container.me.crafting.CraftConfirmContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = CraftConfirmContainer.class, remap = false)
public interface PlanAccess {
    @Invoker("getGrid")
    IGrid ctuxGrid();

    @Accessor("result")
    ICraftingJob ctuxJob();
}
