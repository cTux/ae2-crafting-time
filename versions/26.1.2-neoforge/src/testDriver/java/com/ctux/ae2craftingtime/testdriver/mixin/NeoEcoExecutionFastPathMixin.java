package com.ctux.ae2craftingtime.testdriver.mixin;

import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic;
import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingDispatchRequest;
import com.ctux.ae2craftingtime.testdriver.DispatchObservation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingFastPathDispatcher", remap = false)
public abstract class NeoEcoExecutionFastPathMixin {
    @Inject(method = {"tryDispatch", "tryExactDispatch"}, at = @At("RETURN"))
    private void observe(CallbackInfoReturnable<Long> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) {
        var scope = DispatchObservation.scope();
        long count = callback.getReturnValueJ();
        if (count > 0 && scope instanceof ECOCraftingCPULogic logic && request.job() != null
                && logic.getJob() == request.job()) DispatchObservation.fastPath(scope, count);
    }
}
