package com.ctux.backport.core.mixin;

import appeng.api.networking.IGridStorage;
import appeng.me.Grid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Grid.class, remap = false)
public interface GridAccess {
    @Invoker("getMyStorage")
    IGridStorage ctuxStorage();
}
