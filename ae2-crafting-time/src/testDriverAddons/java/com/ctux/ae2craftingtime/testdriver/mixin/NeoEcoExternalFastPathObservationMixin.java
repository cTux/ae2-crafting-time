package com.ctux.ae2craftingtime.testdriver.mixin;

import cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU;
import com.ctux.ae2craftingtime.testdriver.DispatchObservation;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingFastPathDispatcher", remap = false)
public abstract class NeoEcoExternalFastPathObservationMixin {
    @Shadow @Final private Object dynamicOutputOwner;

    @Inject(method = "tryDispatch", at = @At("RETURN"), require = 0)
    private void observe(CallbackInfoReturnable<Object> callback) {
        if (callback.getReturnValue() instanceof NeoEcoDispatchResultAccessor dispatch) {
            recordBatch(dispatch.ae2craftingtime_test_driver$acceptedCrafts());
        }
    }

    @Inject(method = "tryExactDispatch", at = @At("RETURN"), require = 0)
    private void observeExact(CallbackInfoReturnable<BigInteger> callback) {
        var count = callback.getReturnValue();
        if (count != null && DispatchObservation.scope() == dynamicOutputOwner) {
            DispatchObservation.fastPath(dynamicOutputOwner, count.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue());
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private void recordBatch(long count) {
        var scope = DispatchObservation.scope();
        if (scope == dynamicOutputOwner || scope instanceof ECOCraftingCPU cpu && cpu.getLogic() == dynamicOutputOwner) {
            DispatchObservation.fastPath(scope, count);
        }
    }
}
