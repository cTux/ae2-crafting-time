package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.stacks.AEKey;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.ctux.ae2craftingtime.core.ThunderboltDispatch;
import com.ctux.ae2craftingtime.mc1201.CoreEventSink;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(
        targets = "com.moakiee.thunderbolt.core.crafting.batch.ParallelBatchCpuHelper",
        remap = false)
public abstract class ThunderboltOutputMixin {
    // Observe only committed pattern outputs. Container remainders have separate calls.
    @WrapOperation(
            method = "registerPatternOutputs",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/moakiee/thunderbolt/api/crafting/batch/BatchJobView;insertWaitingFor(Lappeng/api/stacks/AEKey;J)V"))
    private static void ae2craftingtime$batchOutput(
            @Coerce Object view, AEKey key, long amount, Operation<Void> original) {
        original.call(view, key, amount);
        var id = ((ThunderboltJobAccessor) view).ae2craftingtime$craftingId();
        if (ThunderboltDispatch.owner(id) instanceof CraftingCPUCluster cpu
                && ProfilerBridge.trackingEnabled(cpu)) {
            ProfilerBridge.start(
                    ProfilerBridge.networkId(cpu.getGrid()),
                    cpu,
                    key,
                    amount,
                    cpu.getLevel().getGameTime());
            CoreEventSink.cpu("ae2craftingtime", "cpu-dispatch");
        }
    }
}
