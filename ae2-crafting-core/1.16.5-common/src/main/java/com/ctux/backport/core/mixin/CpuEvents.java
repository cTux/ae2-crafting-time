package com.ctux.backport.core.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.ctux.ae2craftingtime.core.CraftingJobEstimate;
import com.ctux.ae2craftingtime.core.CraftingJobEstimateCodec;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobPrediction;
import com.ctux.backport.core.JobView;
import com.ctux.backport.core.Settings;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCPUCluster.class, remap = false)
public abstract class CpuEvents implements JobView {
    @Shadow private IAEItemStack finalOutput;

    @Shadow @Final private Map<ICraftingPatternDetails, ?> tasks;

    @Shadow
    public abstract long getElapsedTime();

    @Shadow
    private IGrid getGrid() {
        throw new AssertionError();
    }

    @Unique private CraftingJobEstimate ctuxGraph;

    @Override
    public CraftingJobEstimate ctuxPrediction() {
        return ctuxGraph;
    }

    @Unique private java.util.Set<net.minecraft.world.item.Item> ctuxDispatched;

    @Override
    public boolean ctuxWaiting(IAEItemStack stack) {
        return ctuxDispatched != null && !ctuxDispatched.contains(stack.getItem());
    }

    @Shadow private appeng.crafting.MECraftingInventory inventory;
    @Unique private com.ctux.backport.core.Sawmill ctuxSawmill;

    @Override
    public int ctuxChance(IAEItemStack stack) {
        return ctuxSawmill == null ? 0 : ctuxSawmill.chance(stack);
    }

    @Unique private boolean ctuxRejectedStorage;

    @Inject(
            method = "storeItems",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/me/cluster/implementations/CraftingCPUCluster;markDirty()V"))
    private void ctuxCheckStorage(CallbackInfo ci) {
        ctuxRejectedStorage = !inventory.getItemList().isEmpty();
    }

    @Override
    public boolean ctuxNoSpace() {
        return ctuxRejectedStorage && !inventory.getItemList().isEmpty();
    }

    @Unique private long ctuxRequested;
    @Unique private UUID ctuxIdentity = CraftingSuspension.NO_JOB;
    @Unique private final CraftingSuspension ctuxPause = new CraftingSuspension();
    @Unique private boolean ctuxInterrupted;
    @Unique private UUID ctuxRequester;

    @Shadow
    private void markDirty() {
        throw new AssertionError();
    }

    @Override
    public UUID ctuxJobId() {
        return ctuxIdentity;
    }

    @Override
    public boolean ctuxSuspended() {
        return ctuxPause.suspended();
    }

    @Override
    public void ctuxSuspend(boolean desired) {
        IGrid grid = getGrid();
        if (grid == null || !ctuxPause.set(desired, true, ctuxRequested > 0 && finalOutput != null))
            return;
        ctuxInterrupted = true;
        DebugHub.emit(
                DebugEvent.Side.SERVER,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.SERVER,
                                DebugEvent.Module.CORE,
                                DebugEvent.Kind.SUSPENSION,
                                DebugHub.job(this),
                                desired ? "ae2craftingcore:suspend" : "ae2craftingcore:resume",
                                DebugEvent.Outcome.ACCEPTED));
        var history = NetworkHistory.of(grid);
        history.recipes.setSuspended(
                this, desired, grid.getPivot().getWorld().getLevelData().getGameTime());
        history.incidents.finish(this, NetworkHistory.network(grid));
        history.setDirty();
        markDirty();
    }

    @Inject(method = "executeCrafting", at = @At("HEAD"), cancellable = true)
    private void ctuxBlockDispatch(CallbackInfo ci) {
        if (ctuxSuspended()) ci.cancel();
    }

    @Shadow
    public abstract long getRemainingItemCount();

    @Inject(method = "updateCraftingLogic", at = @At("HEAD"))
    private void ctuxWatch(CallbackInfo ci) {
        if (ctuxSuspended() && !Settings.enabled(OptionFeature.CRAFTING_SUSPENSION))
            ctuxSuspend(false);

        if (ctuxSuspended() || ctuxRequested <= 0 || finalOutput == null) return;
        IGrid grid = getGrid();
        if (grid == null) return;
        long tick = grid.getPivot().getWorld().getLevelData().getGameTime();
        if (tick % 20 != 0) return;
        NetworkHistory history = NetworkHistory.of(grid);
        if (!Settings.enabled(OptionFeature.DELAYED_DETECTION)
                || !Settings.enabled(OptionFeature.PROFILING)) {
            history.incidents.finish(this, NetworkHistory.network(grid));
            return;
        }
        if (history.incidents.tick(
                this,
                NetworkHistory.key(grid, finalOutput),
                getRemainingItemCount(),
                tick,
                grid,
                tasks.keySet(),
                ctuxRequester)) history.setDirty();
    }

    @Inject(
            method = {"destroy", "cancel", "completeJob"},
            at = @At("HEAD"))
    private void ctuxFinish(CallbackInfo ci) {
        ctuxSawmill = null;
        ctuxDispatched = null;
        ctuxGraph = null;
        ctuxPause.read(false, false);
        ctuxIdentity = CraftingSuspension.NO_JOB;
        IGrid grid = getGrid();
        if (grid == null) return;
        var history = NetworkHistory.of(grid);
        history.incidents.finish(this, NetworkHistory.network(grid));
        history.recipes.clearPending(this);
        history.setDirty();
    }

    @Override
    public long ctuxAmount() {
        return ctuxRequested;
    }

    @Override
    public IAEItemStack ctuxOutput() {
        return finalOutput;
    }

    @Override
    public IGrid ctuxGrid() {
        return getGrid();
    }

    @Shadow
    private void postCraftingStatusChange(IAEItemStack stack) {
        throw new AssertionError();
    }

    @Redirect(
            method = {"executeCrafting", "injectItems"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/me/cluster/implementations/CraftingCPUCluster;postCraftingStatusChange(Lappeng/api/storage/data/IAEItemStack;)V"))
    private void ctuxProgress(CraftingCPUCluster cpu, IAEItemStack stack) {
        postCraftingStatusChange(stack);
        if (!Settings.enabled(OptionFeature.PROFILING)) return;
        IGrid grid = getGrid();
        if (grid == null) return;
        var history = NetworkHistory.of(grid);
        var key = NetworkHistory.key(grid, stack);
        long tick = grid.getPivot().getWorld().getLevelData().getGameTime();
        long amount = stack.getStackSize();
        if (amount > 0) {
            if (ctuxSawmill != null) ctuxSawmill.dispatch(grid, stack);
            if (ctuxDispatched != null) ctuxDispatched.add(stack.getItem());
            history.recipes.start(key, this, amount, ProfileUnit.ITEM, tick);
        } else if (amount < 0) {
            if (ctuxGraph != null) ctuxGraph.complete(key, -amount);
            history.recipes.completeDispatched(key, this, -amount, tick);
            history.recipes.flushCompletedSamples();
            history.setDirty();
        }
    }

    @Inject(method = "submitJob", at = @At("RETURN"))
    private void ctuxStarted(
            IGrid grid,
            ICraftingJob job,
            IActionSource source,
            ICraftingRequester requester,
            CallbackInfoReturnable<ICraftingLink> result) {
        if (result.getReturnValue() == null) return;
        ctuxDispatched =
                Settings.enabled(OptionFeature.WAITING_TRACKING) ? new java.util.HashSet<>() : null;
        ctuxSawmill =
                Settings.enabled(OptionFeature.CHANCE_OUTPUT_DETECTION)
                        ? new com.ctux.backport.core.Sawmill(tasks.keySet())
                        : null;
        ctuxRejectedStorage = false;
        ctuxRequested = finalOutput.getStackSize();
        ctuxIdentity = UUID.randomUUID();
        ctuxRequester = source.player().map(player -> player.getUUID()).orElse(null);
        ctuxInterrupted = false;
        ctuxGraph =
                Settings.enabled(OptionFeature.PROFILING)
                        ? JobPrediction.start(
                                (CraftingCPUCluster) (Object) this,
                                grid,
                                finalOutput,
                                tasks.keySet())
                        : null;
        ctuxPause.read(false, false);
        DebugHub.emit(
                DebugEvent.Side.SERVER,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.SERVER,
                                DebugEvent.Module.CORE,
                                DebugEvent.Kind.JOB_STARTED,
                                DebugHub.beginJob(this),
                                NetworkHistory.key(grid, finalOutput).outputId(),
                                DebugEvent.Outcome.STARTED));
    }

    @Inject(method = "completeJob", at = @At("HEAD"))
    private void ctuxCompleted(CallbackInfo ci) {
        IGrid grid = getGrid();
        if (grid == null || finalOutput == null || ctuxRequested <= 0) return;
        NetworkHistory history = NetworkHistory.of(grid);
        ProfileKey key = NetworkHistory.key(grid, finalOutput);
        history.accuracy.finish(
                this,
                !ctuxInterrupted
                        && Settings.enabled(OptionFeature.PROFILING)
                        && Settings.enabled(OptionFeature.ACCURACY_RECORDING),
                grid.getPivot().getWorld().getLevelData().getGameTime(),
                System.nanoTime());
        if (Settings.enabled(OptionFeature.PROFILING) && !ctuxInterrupted)
            history.profiler.recordJob(key, ProfileUnit.ITEM, ctuxRequested, getElapsedTime());
        history.setDirty();
        ctuxRequested = 0;
        DebugHub.emit(
                DebugEvent.Side.SERVER,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.SERVER,
                                DebugEvent.Module.CORE,
                                DebugEvent.Kind.JOB_FINISHED,
                                DebugHub.endJob(this),
                                key.outputId(),
                                DebugEvent.Outcome.COMPLETED));
    }

    @Inject(
            method = {"destroy", "cancel"},
            at = @At("HEAD"))
    private void ctuxAbortPrediction(CallbackInfo ci) {
        if (getGrid() != null) NetworkHistory.of(getGrid()).accuracy.finish(this, false, 0, 0);
    }

    @Inject(method = "cancel", at = @At("HEAD"))
    private void ctuxCancelled(CallbackInfo ci) {
        ctuxRequested = 0;
        DebugHub.emit(
                DebugEvent.Side.SERVER,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.SERVER,
                                DebugEvent.Module.CORE,
                                DebugEvent.Kind.JOB_CANCELLED,
                                DebugHub.endJob(this),
                                null,
                                DebugEvent.Outcome.CANCELLED));
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void ctuxSave(CompoundTag tag, CallbackInfo ci) {
        if (ctuxGraph != null)
            CraftingJobEstimateCodec.encode(ctuxIdentity, ctuxGraph)
                    .ifPresent(bytes -> tag.putByteArray("ctuxGraph", bytes));
        tag.putLong("ae2craftingcoreRequested", ctuxRequested);
        tag.putUUID("ctuxJob", ctuxIdentity);
        if (ctuxRequester != null && ctuxRequested > 0) tag.putUUID("ctuxRequester", ctuxRequester);
        tag.putBoolean("ctuxPaused", ctuxSuspended());
        tag.putBoolean("ctuxInterrupted", ctuxInterrupted);
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"))
    private void ctuxLoad(CompoundTag tag, CallbackInfo ci) {
        ctuxRequested = tag.getLong("ae2craftingcoreRequested");
        ctuxRequester = tag.hasUUID("ctuxRequester") ? tag.getUUID("ctuxRequester") : null;
        boolean busy = ctuxRequested > 0 && finalOutput != null;
        ctuxIdentity =
                !busy
                        ? CraftingSuspension.NO_JOB
                        : tag.hasUUID("ctuxJob") ? tag.getUUID("ctuxJob") : UUID.randomUUID();
        ctuxGraph =
                busy && tag.contains("ctuxGraph")
                        ? CraftingJobEstimateCodec.decode(tag.getByteArray("ctuxGraph"))
                                .filter(saved -> saved.jobId().equals(ctuxIdentity))
                                .map(saved -> CraftingJobEstimate.restore(saved.graph()))
                                .orElse(null)
                        : null;
        ctuxPause.read(tag.getBoolean("ctuxPaused"), busy);
        ctuxInterrupted = ctuxSuspended() || tag.getBoolean("ctuxInterrupted");
    }
}
