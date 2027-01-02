package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic;
import com.ctux.ae2craftingtime.mc1201.NeoEcoAccess;
import com.ctux.ae2craftingtime.mc1201.NeoEcoDispatchObserver;
import com.ctux.ae2craftingtime.mc1201.NeoEcoGridObserver;
import java.util.UUID;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic", remap = false)
public abstract class NeoEcoLegacyAccessMixin implements NeoEcoAccess, NeoEcoDispatchObserver {
    @Shadow @Final ECOCraftingCPU cpu;

    @Override
    public IGrid ae2craftingtime$currentGrid() {
        return cpu.getGrid();
    }

    @Override
    public UUID ae2craftingtime$jobId() {
        var link = ((ECOCraftingCPULogic) (Object) this).getLastLink();
        return link == null ? null : link.getCraftingID();
    }

    @Override
    public void ae2craftingtime$dispatched(AEKey key, long amount, Actionable mode) {
        if (mode == Actionable.MODULATE)
            ((NeoEcoGridObserver) this).ae2craftingtime$dispatch(key, amount);
    }

    // Both intermediate and final credits happen before the job can be cleared.
    @ModifyArgs(
            method = "insert",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcn/dancingsnow/neoecoae/api/me/ElapsedTimeTracker;decrementItems(JLappeng/api/stacks/AEKeyType;)V"),
            require = 2,
            allow = 2)
    private void ae2craftingtime$credit(Args args, AEKey key, long requested, Actionable mode) {
        ((NeoEcoGridObserver) this).ae2craftingtime$accepted(key, args.get(0));
    }

    @Inject(method = "finishJob", at = @At("HEAD"))
    private void ae2craftingtime$finish(boolean success, CallbackInfo ci) {
        ((NeoEcoGridObserver) this).ae2craftingtime$finished(success);
    }
}
