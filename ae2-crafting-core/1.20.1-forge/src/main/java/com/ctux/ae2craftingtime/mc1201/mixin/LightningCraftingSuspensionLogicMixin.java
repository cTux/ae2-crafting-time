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
        targets = "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic",
        remap = false,
        priority = 2100)
public abstract class LightningCraftingSuspensionLogicMixin implements NativePlayerPause {
    @Shadow
    public abstract boolean isJobSuspended();

    @Shadow
    public abstract void setJobSuspended(boolean paused);

    @Override
    public boolean ae2craftingtime$suspended() {
        return isJobSuspended();
    }

    @Override
    public void ae2craftingtime$pausePlayer(boolean paused) {
        setJobSuspended(paused);
    }

    @Inject(method = "setJobSuspended", at = @At("HEAD"), cancellable = true)
    private void ae2craftingtime$gateNativePause(boolean paused, CallbackInfo ci) {
        if (paused && !ServerOptionsRuntime.enabled(OptionFeature.CRAFTING_SUSPENSION)) ci.cancel();
    }

    @Inject(method = "setJobSuspended", at = @At("RETURN"))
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

    @Inject(
            method =
                    "tickCraftingLogic(Lappeng/api/networking/energy/IEnergyService;Lappeng/me/service/CraftingService;IJLcom/moakiee/thunderbolt/core/crafting/batch/TickProviderDispatchSchedule;)Lcom/moakiee/ae2lt/crafting/timewheel/Ae2LtTimeWheelCraftingCpuLogic$TickUsage;",
            at = @At("HEAD"))
    private void ae2craftingtime$refreshBudgetPause(CallbackInfoReturnable<Object> cir) {
        ae2craftingtime$syncPause();
    }

    @Inject(method = "executeCraftingBudgeted", at = @At("HEAD"), cancellable = true)
    private void ae2craftingtime$guardDispatch(CallbackInfoReturnable<Object> cir) {
        if (ae2craftingtime$suspended()) cir.setReturnValue(NativePlayerPause.emptyTick(this));
    }
}
