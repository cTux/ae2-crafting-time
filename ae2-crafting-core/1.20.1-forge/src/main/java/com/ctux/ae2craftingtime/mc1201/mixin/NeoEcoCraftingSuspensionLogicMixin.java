package com.ctux.ae2craftingtime.mc1201.mixin;

import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.NativePlayerPause;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
        targets = "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic",
        remap = false,
        priority = 2100)
public abstract class NeoEcoCraftingSuspensionLogicMixin implements NativePlayerPause {
    @Shadow
    public abstract boolean isJobUserPaused();

    @Shadow
    public abstract void setJobUserPaused(boolean paused);

    @Override
    public boolean ae2craftingtime$suspended() {
        return isJobUserPaused();
    }

    @Override
    public void ae2craftingtime$pausePlayer(boolean paused) {
        setJobUserPaused(paused);
    }

    @Inject(method = "setJobUserPaused", at = @At("HEAD"), cancellable = true)
    private void ae2craftingtime$gateNativePause(boolean paused, CallbackInfo ci) {
        if (paused && !ServerOptionsRuntime.enabled(OptionFeature.CRAFTING_SUSPENSION)) ci.cancel();
    }

    @Inject(method = "setJobUserPaused", at = @At("RETURN"))
    private void ae2craftingtime$nativePauseChanged(boolean paused, CallbackInfo ci) {
        ae2craftingtime$syncPause();
    }

    @Inject(
            method =
                    "tickCraftingLogic(Lappeng/api/networking/energy/IEnergyService;Lappeng/me/service/CraftingService;)V",
            at = @At("HEAD"))
    private void ae2craftingtime$refreshPause(CallbackInfo ci) {
        ae2craftingtime$syncPause();
    }

    @Inject(method = "executeCrafting", at = @At("HEAD"), cancellable = true)
    private void ae2craftingtime$guardDispatch(CallbackInfoReturnable<Integer> cir) {
        if (ae2craftingtime$suspended()) cir.setReturnValue(0);
    }
}
