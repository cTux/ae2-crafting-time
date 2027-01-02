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
@Mixin(
        targets = "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingFastPathDispatcher",
        remap = false)
public abstract class NeoEcoExecutionFastPathMixin {
    // 26.2.17 returns a record or a BigInteger. 26.3.2 returns a long for both paths.
    private static final String PREFIX =
            "(Lcn/dancingsnow/neoecoae/crafting/execution/ECOCraftingDispatchRequest;"
                    + "Lappeng/api/networking/crafting/ICraftingProvider;DLappeng/api/networking/energy/IEnergyService;";
    private static final String EXACT =
            "tryExactDispatch" + PREFIX + "Ljava/util/function/Consumer;";

    @Inject(
            method = {
                "tryDispatch",
                EXACT + ")J",
                EXACT + "Ljava/lang/Long;)Ljava/math/BigInteger;"
            },
            at = @At("RETURN"))
    private void observe(
            CallbackInfoReturnable<?> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) {
        var scope = DispatchObservation.scope();
        if (!(scope instanceof ECOCraftingCPULogic logic)
                || request.job() == null
                || logic.getJob() != request.job()) return;
        long count =
                switch (callback.getReturnValue()) {
                    case Long accepted -> accepted;
                    case NeoEcoDispatchResultAccessor batch ->
                            batch.ae2craftingtime_test_driver$acceptedCrafts();
                    case java.math.BigInteger exact ->
                            exact.min(java.math.BigInteger.valueOf(Long.MAX_VALUE)).longValue();
                    case null, default -> 0;
                };
        if (count > 0) DispatchObservation.fastPath(scope, count);
    }
}
