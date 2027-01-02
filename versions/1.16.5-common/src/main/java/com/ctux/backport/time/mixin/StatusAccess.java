package com.ctux.backport.time.mixin;

import appeng.container.me.crafting.CraftingCPUContainer;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CraftingCPUContainer.class, remap = false)
public interface StatusAccess {
    @Accessor("cpu")
    CraftingCPUCluster ctuxCpu();
}
