package com.ctux.ae2craftingtime.testdriver.mixin;

import cn.dancingsnow.neoecoae.grid.crafting.execution.dispatch.ECOCraftingDispatchResult;
import com.ctux.ae2craftingtime.testdriver.DispatchObservation;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.grid.crafting.execution.dispatch.ECOCraftingFastPathDispatcher", remap = false)
public abstract class NeoEcoGridFastPathMixin {
    @Inject(method = "tryDispatch", at = @At("RETURN"))
    private void observe(CallbackInfoReturnable<ECOCraftingDispatchResult> callback) {
        var result = callback.getReturnValue();
        if (result != null) ae2craftingtime$observeBatch(result.acceptedCrafts());
    }

    // Observe only the inner overload. The other overload delegates here.
    @Inject(method = "tryExactDispatch(Lcn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECOCraftingDispatchRequest;"
            + "Lappeng/api/networking/crafting/ICraftingProvider;DLappeng/api/networking/energy/IEnergyService;"
            + "Ljava/util/function/Consumer;Ljava/lang/Long;)Ljava/math/BigInteger;", at = @At("RETURN"))
    private void observeExact(CallbackInfoReturnable<BigInteger> callback) {
        var result = callback.getReturnValue();
        if (result != null && result.signum() > 0) ae2craftingtime$observeBatch(result.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue());
    }

    @Unique
    private void ae2craftingtime$observeBatch(long count) {
        if (count > 0 && DispatchObservation.scope() instanceof NeoEcoGridDispatcherAccessor scope
                && scope.ae2craftingtime_test_driver$dispatcher() == (Object) this) {
            DispatchObservation.fastPath(scope, count);
        }
    }
}
