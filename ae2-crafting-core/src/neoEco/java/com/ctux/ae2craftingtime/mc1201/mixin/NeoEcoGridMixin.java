package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.ctux.ae2craftingtime.core.CraftingJobRecovery;
import com.ctux.ae2craftingtime.mc1201.AddonCpuWorldClock;
import com.ctux.ae2craftingtime.mc1201.CoreIssueObservation;
import com.ctux.ae2craftingtime.mc1201.IntegrationLog;
import com.ctux.ae2craftingtime.mc1201.NeoEcoAccess;
import com.ctux.ae2craftingtime.mc1201.NeoEcoGridObserver;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.SavedEstimateTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic",
        "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic",
        "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic"}, remap = false)
public abstract class NeoEcoGridMixin implements NeoEcoGridObserver {
    @Shadow(remap = false) public abstract boolean hasJob();
    @Shadow(remap = false) public abstract GenericStack getFinalJobOutput();
    @Unique private final AddonCpuWorldClock ae2craftingtime$clock = new AddonCpuWorldClock();
    @Unique private final CraftingJobRecovery ae2craftingtime$recovery = ProfilerBridge.newRecovery();
    @Unique private IGrid ae2craftingtime$grid;
    @Unique private int ae2craftingtime$limit;
    @Unique private int ae2craftingtime$used;

    @Inject(method = "trySubmitJob", at = @At("RETURN"))
    private void ae2craftingtime$submit(IGrid grid, ICraftingPlan plan, IActionSource source,
            ICraftingRequester requester, CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (!cir.getReturnValue().successful()) return;
        ae2craftingtime$recovery.clear();
        ae2craftingtime$grid = grid;
        ae2craftingtime$clock.bind(grid);
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.startJob(ProfilerBridge.networkId(grid), this, plan, tick,
                    System.nanoTime(), ProfilerBridge.jobOwner(source));
            IntegrationLog.cpu("neoecoae", "cpu-submit");
        });
    }

    @Inject(method = "tickCraftingLogic", at = @At("HEAD"))
    private void ae2craftingtime$begin(CallbackInfo ci) {
        ae2craftingtime$used = 0;
        ae2craftingtime$limit = 1;
        if (hasJob()) ae2craftingtime$recover(false);
    }

    @Inject(method = "executeCrafting", at = @At("RETURN"))
    private void ae2craftingtime$capacity(int limit, appeng.me.service.CraftingService crafting,
            appeng.api.networking.energy.IEnergyService energy, net.minecraft.world.level.Level level,
            CallbackInfoReturnable<Integer> cir) {
        ae2craftingtime$limit = Math.max(ae2craftingtime$limit, limit);
        ae2craftingtime$used += Math.min(ae2craftingtime$limit - ae2craftingtime$used, cir.getReturnValueI());
    }

    @Inject(method = "tickCraftingLogic", at = @At("RETURN"))
    private void ae2craftingtime$tick(CallbackInfo ci) {
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.updateCapacity(this, ae2craftingtime$used, ae2craftingtime$limit, tick);
            IntegrationLog.cpu("neoecoae", "cpu-capacity");
            CoreIssueObservation.tick(this, ae2craftingtime$grid, this, tick, ae2craftingtime$clock.server());
        });
    }

    @Override
    public void ae2craftingtime$dispatch(AEKey key, long amount) {
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.start(ProfilerBridge.networkId(ae2craftingtime$grid), this, key, amount, tick);
            IntegrationLog.cpu("neoecoae", "cpu-dispatch");
        });
    }

    @Override
    public void ae2craftingtime$accepted(AEKey key, long amount) {
        if (amount <= 0) return;
        ae2craftingtime$recover(true);
        ae2craftingtime$clock.now().ifPresent(tick -> {
            ProfilerBridge.complete(ProfilerBridge.networkId(ae2craftingtime$grid), this, key, amount, tick);
            IntegrationLog.cpu("neoecoae", "cpu-output");
        });
    }

    @Override
    public void ae2craftingtime$finished(boolean success) {
        var tick = ae2craftingtime$clock.now();
        if (tick.isPresent()) {
            ProfilerBridge.finishJob(this, success, tick.getAsLong(), System.nanoTime(), ae2craftingtime$clock.server());
            IntegrationLog.cpu("neoecoae", "cpu-finish");
        } else {
            ProfilerBridge.finishJob(this, false, 0, 0, null);
        }
        ae2craftingtime$grid = null;
        ae2craftingtime$clock.clear();
        ae2craftingtime$recovery.clear();
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"))
    private void ae2craftingtime$read(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        ae2craftingtime$grid = null;
        ae2craftingtime$clock.clear();
        ProfilerBridge.readEstimate(this, ae2craftingtime$recovery, SavedEstimateTag.read(tag));
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void ae2craftingtime$write(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (!SavedEstimateTag.hasJob(tag)) return;
        var logic = (NeoEcoAccess) this;
        var output = getFinalJobOutput();
        SavedEstimateTag.write(tag, ProfilerBridge.saveEstimate(this, ae2craftingtime$recovery,
                ProfilerBridge.recoveryServer(), logic.ae2craftingtime$jobId(),
                output == null ? null : output.what(), ae2craftingtime$grid));
    }

    @Unique
    private void ae2craftingtime$recover(boolean accepted) {
        var grid = ((NeoEcoAccess) this).ae2craftingtime$currentGrid();
        if (grid != ae2craftingtime$grid || ae2craftingtime$clock.now().isEmpty()) {
            ae2craftingtime$grid = grid;
            if (grid == null) ae2craftingtime$clock.clear();
            else ae2craftingtime$clock.bind(grid);
        }
        var logic = (NeoEcoAccess) this;
        var output = getFinalJobOutput();
        var id = logic.ae2craftingtime$jobId();
        if (accepted && (grid == null || output == null || id == null)) {
            ae2craftingtime$recovery.missedOutput();
            return;
        }
        ProfilerBridge.restoreEstimate(this, ae2craftingtime$recovery, ProfilerBridge.recoveryServer(),
                id, output == null ? null : output.what(), grid, accepted);
    }
}
