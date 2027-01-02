package com.ctux.ae2craftingtime.mc1201.mixin;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.moakiee.thunderbolt.api.crafting.batch.BatchJobView", remap = false)
public interface ThunderboltJobAccessor {
    @Invoker("craftingId")
    UUID ae2craftingtime$craftingId();
}
