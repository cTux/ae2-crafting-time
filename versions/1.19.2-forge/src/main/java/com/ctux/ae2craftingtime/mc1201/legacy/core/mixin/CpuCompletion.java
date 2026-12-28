package com.ctux.ae2craftingtime.mc1201.legacy.core.mixin;

import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.ctux.ae2craftingtime.mc1201.JobHistory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingCpuLogic.class, remap = false)
abstract class CpuCompletion {
    @Shadow @Final private CraftingCPUCluster cluster;

    @Inject(method = "finishJob", at = @At("HEAD"))
    private void recordJob(boolean success, CallbackInfo ci) {
        if (success) JobHistory.record(cluster.getGrid(), cluster.getJobStatus());
    }
}
