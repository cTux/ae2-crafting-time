package com.ctux.ae2craftingtime.mc1201.mixin;

import cn.dancingsnow.neoecoae.api.me.lifecycle.ECOCraftingDispatchEvent;
import cn.dancingsnow.neoecoae.api.me.lifecycle.ECOCraftingJobContext;
import cn.dancingsnow.neoecoae.api.me.lifecycle.ECOCraftingJobResult;
import cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU;
import com.ctux.ae2craftingtime.mc1201.NeoEcoGridObserver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.api.me.lifecycle.ECOCraftingLifecycle", remap = false)
public abstract class NeoEcoLifecycleMixin {
    // Both ordinary and exact batches publish accepted crafts here.
    @Inject(method = "firePatternDispatched", at = @At("HEAD"))
    private static void ae2craftingtime$dispatchEvent(ECOCraftingDispatchEvent event, CallbackInfo ci) {
        if (!(event.job().cpu() instanceof ECOCraftingCPU cpu)) return;
        var observer = (NeoEcoGridObserver) cpu.getLogic();
        var count = event.dispatchedCrafts();
        if (count <= 0) return;
        for (var output : event.pattern().getOutputs()) {
            if (output.amount() <= 0) continue;
            long amount = output.amount() > Long.MAX_VALUE / count ? Long.MAX_VALUE : output.amount() * count;
            observer.ae2craftingtime$dispatch(output.what(), amount);
        }
    }

    @Inject(method = "fireJobFinished", at = @At("HEAD"))
    private static void ae2craftingtime$finishEvent(ECOCraftingJobContext job, ECOCraftingJobResult result,
            CallbackInfo ci) {
        if (job.cpu() instanceof ECOCraftingCPU cpu)
            ((NeoEcoGridObserver) cpu.getLogic()).ae2craftingtime$finished(result.successful());
    }
}
