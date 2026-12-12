package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.service.CraftingService;
import com.ctux.ae2craftingtime.mc1201.BlockReasonNotifier;
import com.ctux.ae2craftingtime.mc1201.DelayedNotificationServer;
import com.ctux.ae2craftingtime.mc1201.Ae2LtGrid;
import com.ctux.ae2craftingtime.mc1201.EstimateRecoveryAccess;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.IntegrationLog;
import com.ctux.ae2craftingtime.mc1201.AddonCpuWorldClock;
import java.lang.reflect.Method;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic", remap = false)
public abstract class Ae2LtTimeWheelCraftingCpuLogicMixin {
    @Unique
    private static Method ae2craftingtime$successfulDispatches;

    @Unique
    private IGrid ae2craftingtime$grid;

    @Unique
    private final AddonCpuWorldClock ae2craftingtime$clock = new AddonCpuWorldClock();

    @Inject(method = "trySubmitJob", at = @At("RETURN"), remap = false)
    private void ae2craftingtime$startJobAccuracy(IGrid grid, ICraftingPlan plan, IActionSource source,
            ICraftingRequester requester, CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (cir.getReturnValue().successful()) {
            ((EstimateRecoveryAccess) this).ae2craftingtime$clearRecovery();
            ae2craftingtime$grid = grid;
            ae2craftingtime$clock.bind(grid);
            ae2craftingtime$clock.now().ifPresent(tick -> {
                ProfilerBridge.startJob(ProfilerBridge.networkId(grid), this, plan, tick,
                        System.nanoTime(), ProfilerBridge.jobOwner(source));
                IntegrationLog.cpu("ae2lt", "cpu-submit");
            });
        }
    }

    @Inject(
            method = "insertWaitingFor(Lcom/moakiee/ae2lt/crafting/timewheel/"
                    + "Ae2LtTimeWheelCraftingCpuLogic$TimeWheelJob;Lappeng/api/stacks/AEKey;J)V",
            at = @At("HEAD"),
            remap = false)
    private void ae2craftingtime$profileExpectedOutput(@Coerce Object activeJob, AEKey what, long amount,
            CallbackInfo ci) {
        if (amount > 0) {
            ae2craftingtime$clock.now().ifPresent(tick -> {
                ProfilerBridge.start(ProfilerBridge.networkId(ae2craftingtime$grid), this, what, amount, tick);
                IntegrationLog.cpu("ae2lt", "cpu-dispatch");
            });
        }
    }

    @Inject(
            method = "extractWaitingFor(Lcom/moakiee/ae2lt/crafting/timewheel/"
                    + "Ae2LtTimeWheelCraftingCpuLogic$TimeWheelJob;Lappeng/api/stacks/AEKey;J)J",
            at = @At("RETURN"),
            remap = false)
    private void ae2craftingtime$profileCompletedOutput(@Coerce Object activeJob, AEKey what, long amount,
            CallbackInfoReturnable<Long> cir) {
        // Standalone final outputs complete waiting demand but fall through to ME storage: insert returns zero.
        if (cir.getReturnValue() > 0) ((EstimateRecoveryAccess) this).ae2craftingtime$recoverEstimate(true);
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.complete(ProfilerBridge.networkId(ae2craftingtime$grid), this, what, cir.getReturnValue(), tick);
            IntegrationLog.positive("ae2lt", "cpu-output", cir.getReturnValue());
        });
    }

    @Inject(method = "finishJob", at = @At("HEAD"), remap = false)
    private void ae2craftingtime$finishJob(boolean success, CallbackInfo ci) {
        ((EstimateRecoveryAccess) this).ae2craftingtime$clearRecovery();
        var tick = ae2craftingtime$clock.now();
        if (tick.isPresent()) ProfilerBridge.finishJob(this, success, tick.getAsLong(), System.nanoTime(),
                ae2craftingtime$clock.server());
        else ProfilerBridge.discardJobWithoutClock(this);
        ae2craftingtime$grid = null;
        ae2craftingtime$clock.clear();
        if (tick.isPresent()) IntegrationLog.cpu("ae2lt", "cpu-finish");
    }

    @Inject(
            method = "tickCraftingLogic(Lappeng/api/networking/energy/IEnergyService;"
                    + "Lappeng/me/service/CraftingService;IJLcom/moakiee/thunderbolt/core/crafting/batch/"
                    + "TickProviderDispatchSchedule;)Lcom/moakiee/ae2lt/crafting/timewheel/"
                    + "Ae2LtTimeWheelCraftingCpuLogic$TickUsage;",
            at = @At("RETURN"),
            remap = false)
    private void ae2craftingtime$trackParallelCapacity(IEnergyService energyService, CraftingService craftingService,
            int maxOps, long maxCopies, @Coerce Object dispatchSchedule, CallbackInfoReturnable<?> cir) {
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.updateCapacity(this, Math.min(maxOps, ae2craftingtime$successfulDispatches(cir.getReturnValue())),
                    maxOps, tick);
            IntegrationLog.cpu("ae2lt", "cpu-capacity");
            DelayedNotificationServer.tick(this, ae2craftingtime$grid, this, tick, ae2craftingtime$clock.server());
        });
    }

    @Inject(method = "restoreJobFromNBT(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/nbt/CompoundTag;"
                    + "Lnet/minecraft/core/HolderLookup$Provider;)V", at = @At("RETURN"), remap = false)
    private void ae2craftingtime$restoredJob(net.minecraft.nbt.CompoundTag job,
            net.minecraft.nbt.CompoundTag overload, net.minecraft.core.HolderLookup.Provider registries,
            CallbackInfo ci) {
        ae2craftingtime$grid = Ae2LtGrid.get(this);
        ae2craftingtime$clock.bind(ae2craftingtime$grid);
        ((EstimateRecoveryAccess) this).ae2craftingtime$recoverEstimate(false);
    }

    @Inject(method = "tickCraftingLogic(Lappeng/api/networking/energy/IEnergyService;"
                    + "Lappeng/me/service/CraftingService;IJLcom/moakiee/thunderbolt/core/crafting/batch/"
                    + "TickProviderDispatchSchedule;)Lcom/moakiee/ae2lt/crafting/timewheel/"
                    + "Ae2LtTimeWheelCraftingCpuLogic$TickUsage;", at = @At("HEAD"), remap = false)
    private void ae2craftingtime$recoverBeforeDispatch(IEnergyService energyService, CraftingService craftingService,
            int maxOps, long maxCopies, @Coerce Object dispatchSchedule, CallbackInfoReturnable<?> cir) {
        if (ae2craftingtime$clock.now().isEmpty()) {
            var grid = Ae2LtGrid.get(this);
            if (grid != null) {
                ae2craftingtime$grid = grid;
                ae2craftingtime$clock.bind(grid);
            }
        }
        ((EstimateRecoveryAccess) this).ae2craftingtime$recoverEstimate(false);
    }

    @Unique
    private static int ae2craftingtime$successfulDispatches(Object usage) {
        try {
            if (ae2craftingtime$successfulDispatches == null) {
                ae2craftingtime$successfulDispatches = usage.getClass().getMethod("successfulDispatches");
            }
            return ((Number) ae2craftingtime$successfulDispatches.invoke(usage)).intValue();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AE2 Lightning Tech TickUsage API changed", e);
        }
    }

}
