package com.ctux.ae2craftingtime.mc1201.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Reads the per-CPU state written by AdvancedAE 26.1.7 without rewriting saved data. */
@Pseudo
@Mixin(targets = "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster", remap = false)
public abstract class AdvancedCpuRestore26Mixin {
    @WrapOperation(method = "readFromNBT", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/storage/ValueInput;childrenListOrEmpty(Ljava/lang/String;)"
                    + "Lnet/minecraft/world/level/storage/ValueInput$ValueInputList;"))
    ValueInput.ValueInputList ae2craftingcore$readWrittenCpuList(ValueInput root, String key,
            Operation<ValueInput.ValueInputList> original) {
        var legacy = original.call(root, key);
        return legacy.iterator().hasNext() ? legacy : original.call(root, "cpus");
    }

    @WrapOperation(method = "readFromNBT", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/storage/ValueInput;childOrEmpty(Ljava/lang/String;)"
                    + "Lnet/minecraft/world/level/storage/ValueInput;"))
    ValueInput ae2craftingcore$readCurrentCpu(ValueInput root, String key, Operation<ValueInput> original,
            @Local(ordinal = 1) ValueInput entry) {
        return original.call(entry, key);
    }
}
