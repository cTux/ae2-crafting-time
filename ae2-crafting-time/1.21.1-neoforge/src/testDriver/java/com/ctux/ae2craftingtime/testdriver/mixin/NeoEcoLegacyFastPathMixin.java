package com.ctux.ae2craftingtime.testdriver.mixin;

import com.ctux.ae2craftingtime.testdriver.DispatchObservation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic", remap = false)
public abstract class NeoEcoLegacyFastPathMixin {
    @Inject(method = "tryPushVerifiedFastPathBatch", at = @At("RETURN"), require = 0)
    private void observeBatch(CallbackInfoReturnable<Integer> callback) {
        if (callback.getReturnValueI() > 0)
            DispatchObservation.fastPath(this, callback.getReturnValueI());
    }
}
