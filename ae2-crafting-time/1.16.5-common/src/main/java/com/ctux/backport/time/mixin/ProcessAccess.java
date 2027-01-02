package com.ctux.backport.time.mixin;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.crafting.CraftingTreeProcess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = CraftingTreeProcess.class, remap = false)
public interface ProcessAccess {
    @Invoker("notRecursive")
    boolean ctuxAllowed(ICraftingPatternDetails pattern);
}
