package com.ctux.ae2craftingtime.testdriver.mixin;

import cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic;
import cn.dancingsnow.neoecoae.grid.crafting.execution.dispatch.ECOCraftingDispatchRequest;
import cn.dancingsnow.neoecoae.grid.crafting.execution.dispatch.ECOCraftingDispatchResult;
import com.ctux.ae2craftingtime.testdriver.DispatchObservation;
import com.llamalad7.mixinextras.sugar.Local;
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
    @Unique private static final String REQUEST =
            "(Lcn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECOCraftingDispatchRequest;"
            + "Lappeng/api/networking/crafting/ICraftingProvider;DLappeng/api/networking/energy/IEnergyService;";
    @Unique private static final String NORMAL = "tryDispatch" + REQUEST
            + "Lcn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECODispatchStallDiagnostics;"
            + "Ljava/util/function/Consumer;)";
    @Unique private static final String EXACT = "tryExactDispatch" + REQUEST + "Ljava/util/function/Consumer;";

    // 20.5.12 and 21.3.2 return the accepted count directly.
    @Inject(method = {NORMAL + "J", EXACT + ")J"}, at = @At("RETURN"), require = 0)
    private void observeLong(CallbackInfoReturnable<Long> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) {
        ae2craftingtime$observeBatch(request, callback.getReturnValueJ());
    }

    @Inject(method = NORMAL + "Lcn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECOCraftingDispatchResult;",
            at = @At("RETURN"), require = 0)
    private void observe(CallbackInfoReturnable<ECOCraftingDispatchResult> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) {
        var result = callback.getReturnValue();
        if (result != null) ae2craftingtime$observeBatch(request, result.acceptedCrafts());
    }

    // Computatio is bundled only on newer clients. Keep its type out of the callback signature.
    @Inject(method = EXACT + ")Lcom/y271727uy/computatio/api/amount/PlannerAmount;", at = @At("RETURN"), require = 0)
    private void observePlanner(CallbackInfoReturnable<?> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) throws ReflectiveOperationException {
        var accepted = callback.getReturnValue();
        ae2craftingtime$observeBatch(request, (long) accepted.getClass().getMethod("longValueSaturated").invoke(accepted));
    }

    // Only the inner overload owns the old exact count.
    @Inject(method = EXACT + "Ljava/lang/Long;)Ljava/math/BigInteger;", at = @At("RETURN"), require = 0)
    private void observeExact(CallbackInfoReturnable<BigInteger> callback,
            @Local(argsOnly = true) ECOCraftingDispatchRequest request) {
        var result = callback.getReturnValue();
        if (result != null) ae2craftingtime$observeBatch(request, result.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue());
    }

    @Unique
    private void ae2craftingtime$observeBatch(ECOCraftingDispatchRequest request, long count) {
        var scope = DispatchObservation.scope();
        // Forge reports the external CPU. NeoForge reports its logic object.
        var owner = scope instanceof ECOCraftingCPU cpu ? cpu.getLogic() : scope;
        if (count > 0 && owner instanceof ECOCraftingCPULogic logic && request.job() != null
                && logic.getJob() == request.job()) DispatchObservation.fastPath(scope, count);
    }
}
