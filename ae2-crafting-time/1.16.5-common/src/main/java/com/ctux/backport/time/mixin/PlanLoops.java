package com.ctux.backport.time.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingJob;
import com.ctux.backport.time.Recurrence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CraftingJob.class, remap = false)
public abstract class PlanLoops implements Recurrence {
    @Unique private final java.util.Set<IAEItemStack> ctuxLoops = new java.util.HashSet<>();

    @Override
    public void ctuxLoop(IAEItemStack item) {
        ctuxLoops.add(item.copy());
    }

    @Override
    public boolean ctuxRecurrent(IAEItemStack item) {
        return ctuxLoops.contains(item);
    }
}
