package com.ctux.ae2craftingtime.mc1201;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.me.service.CraftingService;
import com.ctux.ae2craftingtime.core.ChanceOutputTracker;
import com.ctux.ae2craftingtime.core.CraftProfiler;
import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.CraftingJobEstimate;
import com.ctux.ae2craftingtime.core.CraftingJobRecovery;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.core.StallDiagnostic;
import com.ctux.ae2craftingtime.core.StatsEntry;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TrinityQuantityBounds;
import com.ctux.ae2craftingtime.core.TtcAccuracyStats;
import com.ctux.ae2craftingtime.core.TtcAccuracyTracker;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;

public final class ProfilerBridge {
    private static final class Session {
        final Set<CraftingBlockEntity> removedNodes = new HashSet<>();
        final CraftProfiler profiler;
        final TtcAccuracyTracker accuracy;
        final ChanceOutputTracker chance = new ChanceOutputTracker();
        final Map<ProfileKey, String> displayNames = new ConcurrentHashMap<>();
        final Ae2CraftingTimeSavedData savedData;

        Session(int maxSamples, double outlierMultiplier, Ae2CraftingTimeSavedData savedData) {
            profiler = new CraftProfiler(maxSamples, outlierMultiplier);
            accuracy = new TtcAccuracyTracker(maxSamples);
            this.savedData = savedData;
        }
    }

    private static volatile Session session =
            new Session(
                    ServerOptionsRuntime.coreOwnership()
                            ? ServerOptionsRuntime.current().maxSamples()
                            : Ae2CraftingTimeConfig.MAX_SAMPLES.get(),
                    ServerOptionsRuntime.coreOwnership()
                            ? ServerOptionsRuntime.current().outlierMultiplier()
                            : Ae2CraftingTimeConfig.OUTLIER_MULTIPLIER.get(),
                    null);
    private static final CraftingJobRecovery.Lifecycle RECOVERY =
            new CraftingJobRecovery.Lifecycle();

    public static void beginServer(net.minecraft.server.MinecraftServer server) {
        RECOVERY.begin(server);
    }

    public static void endServer(net.minecraft.server.MinecraftServer server) {
        if (RECOVERY.server() != server) return;
        RECOVERY.stop(server);
        IssueService.clear();
        var config = ServerOptionsRuntime.current();
        session = new Session(config.maxSamples(), config.outlierMultiplier(), null);
    }

    public static net.minecraft.server.MinecraftServer recoveryServer() {
        return (net.minecraft.server.MinecraftServer) RECOVERY.server();
    }

    public static CraftingJobRecovery newRecovery() {
        return new CraftingJobRecovery(RECOVERY);
    }

    public static void readEstimate(Object scope, CraftingJobRecovery recovery, byte[] bytes) {
        session.profiler.removeJobEstimate(scope);
        recovery.read(bytes, integration(scope));
    }

    public static void restoreEstimate(
            Object scope,
            CraftingJobRecovery recovery,
            net.minecraft.server.MinecraftServer server,
            UUID jobId,
            AEKey output,
            IGrid grid,
            boolean acceptedOutput) {
        recovery.attach(
                        server,
                        jobId,
                        output == null ? null : key(output).outputId(),
                        recoveryNetwork(scope, grid),
                        trackingEnabled(scope))
                .ifPresent(estimate -> session.profiler.setJobEstimate(scope, estimate));
        if (acceptedOutput) recovery.missedOutput();
    }

    public static Optional<byte[]> saveEstimate(
            Object scope,
            CraftingJobRecovery recovery,
            net.minecraft.server.MinecraftServer server,
            UUID jobId,
            AEKey output,
            IGrid grid) {
        if (jobId == null || output == null || !trackingEnabled(scope)) return Optional.empty();
        var network = recoveryNetwork(scope, grid);
        var outputId = key(output).outputId();
        var live = session.profiler.jobEstimate(scope);
        if (live.isPresent()) {
            recovery.clear();
            // NeoEco, Lightning Tech and Trinity save multiblock logic after its grid detaches.
            // The live graph retains the submission network; other scopes keep the grid check.
            if (network == null && !detachedIntegration(scope)) return Optional.empty();
            return live.flatMap(
                    estimate -> CraftingJobRecovery.saveLive(jobId, estimate, outputId, network));
        }
        return recovery.savePending(server, jobId, outputId, network, trackingEnabled(scope));
    }

    private static OptionFeature integration(Object scope) {
        if (scope == null) return null;
        var type = scope.getClass().getName();
        if (type.startsWith("net.pedroksl.advanced_ae.")) return OptionFeature.ADVANCED_AE;
        if (type.startsWith("cn.dancingsnow.neoecoae.")) return OptionFeature.NEO_ECO;
        if (type.startsWith("com.moakiee.ae2lt.")) return OptionFeature.AE2_LIGHTNING_TECH;
        if (ProfilerPlatform.TRINITY
                && type.startsWith("com.fish_dan_.data_energistics.common.crafting.trinity."))
            return OptionFeature.DATA_ENERGISTICS_TRINITY;
        return null;
    }

    private static boolean detachedIntegration(Object scope) {
        if (!ProfilerPlatform.DETACHED_RECOVERY) return false;
        var feature = integration(scope);
        return feature == OptionFeature.NEO_ECO
                || feature == OptionFeature.AE2_LIGHTNING_TECH
                || feature == OptionFeature.DATA_ENERGISTICS_TRINITY;
    }

    private static String recoveryNetwork(Object scope, IGrid grid) {
        if (grid == null || detachedIntegration(scope) && grid.getPivot() == null) return null;
        return networkId(grid);
    }

    public static void disabled(OptionFeature feature) {
        RECOVERY.disable(feature);
    }

    public static CraftingJobRecovery.Lifecycle.Stamp recoveryStamp(Object scope) {
        return RECOVERY.stamp(integration(scope));
    }

    public static void observeProviders(
            String networkId, Object scope, IPatternDetails pattern, boolean hasProvider) {
        if (!trackingEnabled(scope)) return;
        var outputs = patternOutputs(networkId, pattern);
        ProviderStartTracker.noteDispatch(scope, pattern, outputs);
        observeProviders(scope, pattern, outputs, hasProvider);
    }

    static void observeProviders(
            Object scope,
            IPatternDetails pattern,
            Map<ProfileKey, Long> outputs,
            boolean hasProvider) {
        if (!trackingEnabled(scope)) return;
        if (ServerOptionsRuntime.enabled(
                com.ctux.ae2craftingtime.core.OptionFeature.NO_PROVIDER_DETECTION))
            session.profiler.observeProviders(scope, pattern, outputs, hasProvider);
    }

    public static void observeChanceOutput(
            String networkId,
            Object scope,
            IPatternDetails pattern,
            Map<AEKey, Integer> verifiedChance) {
        if (!isEnabled() || scope == null || pattern == null) return;
        var outputs = new HashSet<ProfileKey>();
        var chances = new HashMap<ProfileKey, Integer>();
        for (var output : pattern.getOutputs()) {
            var key = key(networkId, output.what());
            outputs.add(key);
            var chance = verifiedChance.get(output.what());
            if (chance != null) chances.put(key, chance);
        }
        session.chance.observe(scope, outputs, chances);
    }

    static Map<ProfileKey, Long> patternOutputs(String networkId, IPatternDetails pattern) {
        var outputs = new HashMap<ProfileKey, Long>();
        for (var output : pattern.getOutputs()) {
            outputs.merge(key(networkId, output.what()), output.amount(), Long::sum);
        }
        return outputs;
    }

    public static void clearChanceEvidence() {
        session.chance.clearAll();
    }

    public static java.util.OptionalInt chanceOutput(Object scope, ProfileKey key) {
        return scope == null
                        || !isEnabled()
                        || !ServerOptionsRuntime.enabled(
                                com.ctux.ae2craftingtime.core.OptionFeature.CHANCE_OUTPUT_DETECTION)
                ? java.util.OptionalInt.empty()
                : session.chance.chance(scope, key);
    }

    public static void observeDispatchPower(
            String networkId,
            Object scope,
            IPatternDetails pattern,
            double required,
            double extracted,
            long tick) {
        if (!trackingEnabled(scope)) return;
        var outputs = patternOutputs(networkId, pattern);
        ProviderStartTracker.noteDispatch(scope, pattern, outputs);
        observeDispatchPower(scope, pattern, outputs, required, extracted, tick);
    }

    static void observeDispatchPower(
            Object scope,
            IPatternDetails pattern,
            Map<ProfileKey, Long> outputs,
            double required,
            double extracted,
            long tick) {
        if (!trackingEnabled(scope)) return;
        if (ServerOptionsRuntime.enabled(
                com.ctux.ae2craftingtime.core.OptionFeature.NO_POWER_DETECTION))
            session.profiler.observeDispatchPower(
                    scope, pattern, outputs, required, extracted, tick);
    }

    public static void observeProviderDispatch(
            String networkId,
            Object scope,
            IPatternDetails pattern,
            CraftingBlockReason reason,
            long tick) {
        if (!trackingEnabled(scope)) return;
        var outputs = patternOutputs(networkId, pattern);
        observeProviderDispatch(scope, pattern, outputs, reason, tick);
    }

    static void observeProviderDispatch(
            Object scope,
            IPatternDetails pattern,
            Map<ProfileKey, Long> outputs,
            CraftingBlockReason reason,
            long tick) {
        if (!trackingEnabled(scope)) return;
        if (reason == null || reasonEnabled(reason))
            session.profiler.observeProviderDispatch(scope, pattern, outputs, reason, tick);
    }

    public static java.util.Map<ProfileKey, com.ctux.ae2craftingtime.core.CraftingBlockReason>
            blockReasons(Object scope, IGrid grid, long tick) {
        if (grid == null || session.profiler.isSuspended(scope)) {
            return java.util.Map.of();
        }
        return blockReasons(scope, tick, liveBlockReasons(scope, grid, tick));
    }

    public static Map<ProfileKey, CraftingBlockReason> blockReasons(
            Object scope, long tick, Map<ProfileKey, CraftingBlockReason> live) {
        for (var entry : live.entrySet()) {
            session.profiler.rememberBlockReason(entry.getKey(), entry.getValue(), tick);
        }
        var merged = new java.util.HashMap<>(live);
        session.profiler
                .rememberedReasons(scope)
                .forEach(
                        (key, reason) -> {
                            if (reasonEnabled(reason)) merged.putIfAbsent(key, reason);
                        });
        return merged;
    }

    public static java.util.Map<ProfileKey, CraftingBlockReason> liveBlockReasons(
            Object scope, IGrid grid, long tick) {
        if (grid == null || scope == null || session.profiler.isSuspended(scope))
            return java.util.Map.of();
        var live = session.profiler.blockReasons(scope, tick, missingProviders(scope, grid));
        live.entrySet().removeIf(entry -> !reasonEnabled(entry.getValue()));
        return live;
    }

    public static Set<ProfileKey> liveDelayedKeys(Object scope, long tick) {
        return session.profiler.liveDelayedKeys(scope, tick);
    }

    public static Set<ProfileKey> missingProviders(Object scope, IGrid grid) {
        isEnabled();
        return grid == null
                        || session.profiler.isSuspended(scope)
                        || !ServerOptionsRuntime.enabled(
                                com.ctux.ae2craftingtime.core.OptionFeature.NO_PROVIDER_DETECTION)
                ? Set.of()
                : session.profiler.missingProviderOutputs(
                        scope,
                        pattern ->
                                ((CraftingService) grid.getCraftingService())
                                        .getProviders((IPatternDetails) pattern)
                                        .iterator()
                                        .hasNext());
    }

    public static void start(String networkId, GenericStack output, long tick) {
        if (output == null || !isEnabled()) {
            return;
        }
        start(networkId, output.what(), output.amount(), tick);
    }

    public static void start(String networkId, AEKey what, long amount, long tick) {
        start(networkId, ProfilerBridge.class, what, amount, tick);
    }

    public static void start(String networkId, Object scope, AEKey what, long amount, long tick) {
        if (what == null
                || amount <= 0
                || !isEnabled()
                || !ServerOptionsRuntime.scopeEnabled(scope)
                || !ServerOptionsRuntime.keyEnabled(what)) {
            return;
        }
        var profileKey = key(networkId, what);
        try {
            session.displayNames.put(profileKey, what.getDisplayName().getString());
        } catch (Exception ignored) {
            // Display name is best-effort; output id remains the fallback.
        }
        session.profiler.start(profileKey, scope, normalizeAmount(what, amount), unit(what), tick);
    }

    public static void complete(String networkId, AEKey what, long amount, long tick) {
        complete(networkId, ProfilerBridge.class, what, amount, tick);
    }

    public static void withdraw(String networkId, Object scope, AEKey what, long amount) {
        if (what != null && amount > 0 && isEnabled() && ServerOptionsRuntime.scopeEnabled(scope))
            session.profiler.withdraw(key(networkId, what), scope, normalizeAmount(what, amount));
    }

    /** Advances a restored graph without fabricating a dispatch timestamp or timing sample. */
    public static void completeRestoredEstimate(
            String networkId, Object scope, AEKey what, long amount) {
        if (what != null && amount > 0 && isEnabled() && ServerOptionsRuntime.scopeEnabled(scope))
            session.profiler
                    .jobEstimate(scope)
                    .ifPresent(
                            estimate ->
                                    estimate.complete(
                                            key(networkId, what), normalizeAmount(what, amount)));
    }

    public static void discardUnsupportedJob(Object scope) {
        session.profiler.clearPending(scope);
        ProviderStartTracker.clear(scope);
        session.chance.clear(scope);
    }

    public static void complete(
            String networkId, Object scope, AEKey what, long amount, long tick) {
        complete(networkId, scope, what, amount, tick, null);
    }

    public static void complete(
            String networkId,
            Object scope,
            AEKey what,
            long amount,
            long tick,
            net.minecraft.server.MinecraftServer server) {
        complete(networkId, scope, what, amount, tick, server, false);
    }

    public static void completeDispatched(
            String networkId,
            Object scope,
            AEKey what,
            long amount,
            long tick,
            net.minecraft.server.MinecraftServer server) {
        complete(networkId, scope, what, amount, tick, server, true);
    }

    private static void complete(
            String networkId,
            Object scope,
            AEKey what,
            long amount,
            long tick,
            net.minecraft.server.MinecraftServer server,
            boolean requireDispatch) {
        if (what == null || !isEnabled()) {
            return;
        }
        if (!ServerOptionsRuntime.scopeEnabled(scope)) {
            discardDisabledScope(scope, tick, server);
            return;
        }
        if (!ServerOptionsRuntime.keyEnabled(what)) {
            return;
        }
        var profileKey = key(networkId, what);
        var normalizedAmount = normalizeAmount(what, amount);
        if (requireDispatch) {
            if (!session.profiler.completeDispatched(profileKey, scope, normalizedAmount, tick))
                return;
        } else if (!session.profiler.complete(profileKey, scope, normalizedAmount, tick)) {
            session.profiler.completeUniquePending(profileKey, normalizedAmount, tick);
        }
        String debugOutputJob = com.ctux.ae2craftingtime.core.DebugHub.job(scope);
        if (debugOutputJob != null)
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                    () ->
                            com.ctux.ae2craftingtime.core.DebugEvent.of(
                                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                                    com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                                    com.ctux.ae2craftingtime.core.DebugEvent.Kind.OUTPUT_ACCEPTED,
                                    debugOutputJob,
                                    com.ctux.ae2craftingtime.core.DebugEvent.safeResource(
                                            what.getId().toString()),
                                    com.ctux.ae2craftingtime.core.DebugEvent.Outcome.ACCEPTED));
        // A reloaded CPU can accept its final output without invoking finishJob.
        // The last completed output must still clear its persistent plate.
        var owner = session.profiler.jobOwner(scope).orElse(null);
        if (server != null && !session.profiler.hasActiveOutput(profileKey, owner)) {
            CorePresentationSink.clearKey(scope, profileKey, server);
            if (owner == null) ProviderLocateRecords.removeStarts(Set.of(profileKey));
            else ProviderLocateRecords.removeStarts(Set.of(profileKey), owner);
            if (owner == null) ProviderLocateRecords.removeRecordsForKeys(Set.of(profileKey));
            else ProviderLocateRecords.removeRecordsForKeys(Set.of(profileKey), owner);
        }
    }

    static void checkRemovedCpu(CraftingBlockEntity host) {
        session.removedNodes.add(host);
    }

    // Grid splits also remove nodes. Wait until chunk saving and block removal have finished.
    private static void releaseRemovedCpus(Session current) {
        for (var host : current.removedNodes) {
            if (!host.isRemoved() || !host.isCoreBlock()) continue;
            var scope = host.getCluster();
            if (scope == null) continue;
            current.accuracy.finish(scope, false, 0, 0);
            current.profiler.detach(scope);
            releaseScope(scope, recoveryServer());
            com.ctux.ae2craftingtime.core.DebugHub.endJob(scope);
        }
        current.removedNodes.clear();
    }

    public static boolean flushCompletedSamples() {
        releaseRemovedCpus(session);
        var current = session;
        var enabled = isEnabled();
        flushProviderState();
        if (!enabled) return false;
        var changed = current.profiler.flushCompletedSamples();
        if (current.savedData != null) {
            if (ServerOptionsRuntime.enabled(
                    com.ctux.ae2craftingtime.core.OptionFeature.SAVE_HISTORY))
                current.savedData.updateSamples(current.profiler.takeChangedSamples());
        }
        return changed;
    }

    public static void startJob(
            String networkId, Object scope, ICraftingPlan plan, long tick, long nanoTime) {
        startJob(networkId, scope, plan, tick, nanoTime, null);
    }

    public static void startJob(
            String networkId,
            Object scope,
            ICraftingPlan plan,
            long tick,
            long nanoTime,
            UUID owner) {
        startJob(networkId, scope, plan, tick, nanoTime, owner, false);
    }

    public static void startExternalJob(
            String networkId, Object scope, ICraftingPlan plan, long tick, UUID owner) {
        long now = System.nanoTime();
        if (session.profiler.tracksExternalJob(scope))
            finishJob(scope, false, tick, now, recoveryServer());
        startJob(networkId, scope, plan, tick, now, owner, true);
    }

    private static void startJob(
            String networkId,
            Object scope,
            ICraftingPlan plan,
            long tick,
            long nanoTime,
            UUID owner,
            boolean external) {
        if (plan == null
                || plan.finalOutput() == null
                || !isEnabled()
                || !ServerOptionsRuntime.scopeEnabled(scope)) {
            return;
        }

        var craftedAmounts = new KeyCounter();
        craftedAmounts.addAll(plan.emittedItems());
        for (var entry : plan.patternTimes().entrySet()) {
            for (var output : entry.getKey().getOutputs()) {
                craftedAmounts.add(output.what(), output.amount() * entry.getValue());
            }
        }

        int knownRows = 0;
        int totalRows = 0;
        var remainingAmounts = new HashMap<ProfileKey, Long>();
        var sourceKeys = new ArrayList<AEKey>();
        for (var crafted : craftedAmounts) {
            if (crafted.getLongValue() <= 0) {
                continue;
            }
            totalRows++;
            var key = key(networkId, crafted.getKey());
            sourceKeys.add(crafted.getKey());
            remainingAmounts.put(key, normalizeAmount(crafted.getKey(), crafted.getLongValue()));
            var stats = session.profiler.stats(key);
            if (!stats.isEmpty()
                    && TimeEstimate.milliseconds(
                                    normalizeAmount(crafted.getKey(), crafted.getLongValue()),
                                    stats.get())
                            .isPresent()) knownRows++;
        }
        publishJob(
                networkId,
                scope,
                plan.finalOutput().what(),
                remainingAmounts,
                sourceKeys,
                dependencies(networkId, plan, craftedAmounts),
                plan.patternTimes().keySet().stream()
                        .map(
                                pattern -> {
                                    Set<ProfileKey> keys = new HashSet<>();
                                    for (var output : pattern.getOutputs())
                                        keys.add(key(networkId, output.what()));
                                    return keys;
                                })
                        .toList(),
                knownRows,
                totalRows,
                tick,
                nanoTime,
                owner,
                external);
    }

    /**
     * Trinity's legacy patternTimes/emittedItems projection can be empty for a real scheduled
     * craft.
     */
    public static void startTrinityJob(
            String networkId,
            Object scope,
            ICraftingPlan plan,
            Map<AEKey, java.math.BigInteger> exactOutputs,
            TrinityQuantityBounds.Projection projection,
            CraftingJobEstimate.DependencyGraph graph,
            long tick,
            long nanoTime,
            UUID owner) {
        if (plan == null
                || plan.finalOutput() == null
                || !isEnabled()
                || !ServerOptionsRuntime.scopeEnabled(scope)) return;
        var rows = new HashMap<ProfileKey, Long>();
        projection
                .normalizedByOutput()
                .forEach(
                        (id, amount) -> {
                            if (amount > 0) rows.put(new ProfileKey(networkId, id), amount);
                        });
        var sourceKeys = new ArrayList<AEKey>();
        exactOutputs.forEach(
                (key, amount) -> {
                    if (amount.signum() > 0) sourceKeys.add(key);
                });
        int knownRows = 0;
        for (var row : rows.entrySet()) {
            var stats = session.profiler.stats(row.getKey());
            if (!stats.isEmpty()
                    && TimeEstimate.milliseconds(row.getValue(), stats.get()).isPresent())
                knownRows++;
        }
        publishJob(
                networkId,
                scope,
                plan.finalOutput().what(),
                rows,
                sourceKeys,
                graph,
                List.of(),
                knownRows,
                rows.size(),
                tick,
                nanoTime,
                owner,
                false);
    }

    private static void publishJob(
            String networkId,
            Object scope,
            AEKey finalOutput,
            Map<ProfileKey, Long> remainingAmounts,
            List<AEKey> sourceKeys,
            CraftingJobEstimate.DependencyGraph graph,
            Iterable<Set<ProfileKey>> chancePatterns,
            int knownRows,
            int totalRows,
            long tick,
            long nanoTime,
            UUID owner,
            boolean external) {
        var jobEstimate =
                new CraftingJobEstimate(key(networkId, finalOutput), remainingAmounts, graph);
        session.profiler.startWaiting(
                scope,
                ServerOptionsRuntime.enabled(
                                com.ctux.ae2craftingtime.core.OptionFeature.WAITING_TRACKING)
                        ? remainingAmounts.keySet()
                        : Set.of(),
                tick);
        session.profiler.setJobOwner(scope, owner);
        if (external) {
            session.profiler.setExternalJobEstimate(scope, jobEstimate);
        } else {
            session.profiler.setJobEstimate(scope, jobEstimate);
        }
        String debugJob = com.ctux.ae2craftingtime.core.DebugHub.beginJob(scope);
        if (debugJob != null)
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                    () ->
                            com.ctux.ae2craftingtime.core.DebugEvent.of(
                                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                                    com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                                    com.ctux.ae2craftingtime.core.DebugEvent.Kind.JOB_STARTED,
                                    debugJob,
                                    com.ctux.ae2craftingtime.core.DebugEvent.safeResource(
                                            finalOutput.getId().toString()),
                                    com.ctux.ae2craftingtime.core.DebugEvent.Outcome.STARTED));
        ProviderStartTracker.clear(scope);
        session.chance.plan(scope, chancePatterns);
        for (var original : sourceKeys)
            ProviderLocateRecords.noteStart(
                    key(networkId, original), owner, "", null, displayNameOf(original), original);
        var predictedSeconds =
                jobEstimate
                        .remainingEstimate(ProfilerBridge::estimateMilliseconds)
                        .map(value -> value.durationMs() / 1000.0)
                        .orElse(0.0);
        if (ServerOptionsRuntime.enabled(
                com.ctux.ae2craftingtime.core.OptionFeature.ACCURACY_RECORDING))
            session.accuracy.start(
                    key(networkId, finalOutput),
                    scope,
                    predictedSeconds,
                    knownRows,
                    totalRows,
                    tick,
                    nanoTime);
    }

    private static CraftingJobEstimate.DependencyGraph dependencies(
            String networkId, ICraftingPlan plan, KeyCounter craftedAmounts) {
        var crafted = new HashSet<ProfileKey>();
        for (var stack : craftedAmounts) {
            if (stack.getLongValue() > 0) {
                crafted.add(key(networkId, stack.getKey()));
            }
        }

        var patterns = new ArrayList<CraftingJobEstimate.Pattern>();
        for (var entry : plan.patternTimes().entrySet()) {
            var inputs = new ArrayList<Set<ProfileKey>>();
            for (var input : entry.getKey().getInputs()) {
                var candidates = new HashSet<ProfileKey>();
                for (var possible : input.getPossibleInputs()) {
                    candidates.add(key(networkId, possible.what()));
                }
                inputs.add(candidates);
            }
            var outputs = new ArrayList<ProfileKey>();
            for (var output : entry.getKey().getOutputs()) {
                outputs.add(key(networkId, output.what()));
            }
            patterns.add(new CraftingJobEstimate.Pattern(entry.getValue(), outputs, inputs));
        }
        return CraftingJobEstimate.dependencies(crafted, patterns);
    }

    private static Optional<TtcEstimate> estimateMilliseconds(ProfileKey key, long amount) {
        if (amount <= 0) {
            return Optional.empty();
        }
        var stats = session.profiler.stats(key);
        return stats.isEmpty() ? Optional.empty() : TimeEstimate.milliseconds(amount, stats.get());
    }

    public static Optional<TtcEstimate> remainingJobEstimate(Object scope, IGrid grid, long tick) {
        var blocked = new HashSet<>(blockReasons(scope, grid, tick).keySet());
        blocked.addAll(liveDelayedKeys(scope, tick));
        return scope == null || !isEnabled() || !ServerOptionsRuntime.scopeEnabled(scope)
                ? Optional.empty()
                : session.profiler.remainingJobEstimate(
                        scope, ProfilerBridge::estimateMilliseconds, blocked);
    }

    public static Optional<TtcEstimate> remainingJobEstimate(Object scope) {
        return scope == null || !isEnabled() || !ServerOptionsRuntime.scopeEnabled(scope)
                ? Optional.empty()
                : session.profiler.remainingJobEstimate(
                        scope, ProfilerBridge::estimateMilliseconds);
    }

    /** A read-only graph snapshot for native saved-job verification. */
    public static Optional<CraftingJobEstimate.Snapshot> activeJobGraph(Object scope) {
        return scope == null || !isEnabled() || !ServerOptionsRuntime.scopeEnabled(scope)
                ? Optional.empty()
                : session.profiler.jobEstimate(scope).flatMap(CraftingJobEstimate::snapshot);
    }

    public static boolean isSuspended(Object scope) {
        return session.profiler.isSuspended(scope);
    }

    public static boolean tracksExternalJob(Object scope) {
        return trackingEnabled(scope) && session.profiler.tracksExternalJob(scope);
    }

    public static void setSuspended(
            Object scope,
            boolean suspended,
            long tick,
            net.minecraft.server.MinecraftServer server) {
        if (scope == null || !session.profiler.setSuspended(scope, suspended, tick)) return;
        if (suspended) session.accuracy.finish(scope, false, tick, System.nanoTime());
        CorePresentationSink.clearWarnings(scope);
        IssueService.finish(scope);
        CorePresentationSink.clearScope(scope, server);
    }

    public static void rebindJobEstimate(Object previousScope, Object currentScope) {
        if (isEnabled()) {
            session.profiler.rebindJobEstimate(previousScope, currentScope);
        }
    }

    public static UUID jobOwner(appeng.api.networking.security.IActionSource source) {
        if (source == null) {
            return null;
        }
        try {
            var player = source.player();
            if (player.isEmpty() || player.get() == null) {
                return null;
            }
            return player.get().getUUID();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static Optional<UUID> jobOwner(Object scope) {
        if (scope == null || !isEnabled() || !ServerOptionsRuntime.scopeEnabled(scope)) {
            return Optional.empty();
        }
        return session.profiler.jobOwner(scope);
    }

    public static List<CraftProfiler.DelayedEvent> pollNewlyDelayed(Object scope, long tick) {
        if (scope == null || !isEnabled() || session.profiler.isSuspended(scope)) {
            return List.of();
        }
        return session.profiler.pollNewlyDelayed(scope, tick);
    }

    static Map<ProfileKey, StallDiagnostic> delayedDiagnostics(Object scope, long tick) {
        return session.profiler.delayedDiagnostics(scope, tick);
    }

    public static List<CraftProfiler.DelayedEvent> pollNewlyDelayed(
            Object scope, long tick, Map<ProfileKey, StallDiagnostic> diagnostics) {
        return session.profiler.pollNewlyDelayed(scope, tick, diagnostics);
    }

    public static boolean discardDisabledScope(
            Object scope, long tick, net.minecraft.server.MinecraftServer server) {
        if (scope == null || ServerOptionsRuntime.scopeEnabled(scope)) return false;
        if (!session.profiler.scopedKeys(scope).isEmpty()) finishJob(scope, false, tick, 0, server);
        return true;
    }

    /**
     * Outputs whose stall cleared while the scope still runs, drained once per key. The notify path
     * turns these into explicit highlight clears so plates vanish even with a closed screen and no
     * snapshot.
     */
    public static List<ProfileKey> pollResolvedDelayed(Object scope) {
        if (scope == null || !isEnabled()) {
            return List.of();
        }
        return session.profiler.pollResolvedDelayed(scope);
    }

    public static String displayName(ProfileKey key) {
        if (key == null) {
            return "?";
        }
        var name = session.displayNames.get(key);
        return name != null && !name.isBlank() ? name : key.outputId();
    }

    public static String dimensionId(IGrid grid) {
        if (grid == null || grid.getPivot() == null) {
            return "";
        }
        try {
            return ProfilerPlatform.dimension(grid.getPivot().getLevel());
        } catch (Exception ignored) {
            return "";
        }
    }

    public static String dimensionId(net.minecraft.server.level.ServerLevel level) {
        return level == null ? "" : ProfilerPlatform.dimension(level);
    }

    /**
     * Provider positions for a delayed output: freshly resolved through the live grid first,
     * persisted fallback second, empty when not locatable.
     */
    public static List<BlockPos> locatePositions(Object scope, IGrid grid, ProfileKey key) {
        if (scope == null || key == null) {
            return List.of();
        }
        var live = ProviderStartTracker.positions(grid, scope, key);
        if (!live.isEmpty()) {
            return live;
        }
        var owner = jobOwner(scope).orElse(null);
        return (owner == null
                        ? ProviderLocateRecords.startFor(key)
                        : ProviderLocateRecords.startFor(key, owner))
                .map(ProviderLocateRecords.ProviderStartInfo::positions)
                .orElse(List.of());
    }

    public static AEKey displayKey(Object scope, ProfileKey key) {
        var live = ProviderStartTracker.displayKey(scope, key);
        var owner = jobOwner(scope).orElse(null);
        return live.orFallback(
                (owner == null
                                ? ProviderLocateRecords.startFor(key)
                                : ProviderLocateRecords.startFor(key, owner))
                        .map(ProviderLocateRecords.ProviderStartInfo::displayKey)
                        .orElse(null));
    }

    public static void replaceProviderStart(
            ProfileKey key, UUID owner, List<BlockPos> positions, String outputName) {
        ProviderLocateRecords.replaceStart(key, owner, positions, outputName);
    }

    public static void replaceProviderStart(
            ProfileKey key,
            UUID owner,
            String dimensionId,
            List<BlockPos> positions,
            String outputName,
            AEKey displayKey) {
        ProviderLocateRecords.replaceStart(
                key, owner, dimensionId, positions, outputName, displayKey);
    }

    /**
     * Whether any live scope still reports the key as delayed. Keeps an identical output's red
     * plate when one CPU/network recovers or finishes while another still needs it.
     */
    public static boolean isStillDelayed(ProfileKey key) {
        if (key == null || !isEnabled()) {
            return false;
        }
        return session.profiler.isDelayed(key);
    }

    public static boolean hasPending(ProfileKey key) {
        return session.profiler.hasPending(key);
    }

    private static void flushProviderState() {
        var current = session;
        if (current.savedData == null
                || !ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.SAVE_HISTORY)) return;
        if (ProviderLocateRecords.takeDirty()) {
            current.savedData.replaceProviderStarts(ProviderLocateRecords.snapshotStarts());
            current.savedData.replaceProviderRecords(ProviderLocateRecords.snapshotRecords());
        }
        current.profiler.takeChangedStatuses().ifPresent(current.savedData::replaceStatuses);
    }

    public static void finishJob(Object scope, boolean success, long tick, long nanoTime) {
        finishJob(scope, success, tick, nanoTime, null);
    }

    public static void finishJob(
            Object scope,
            boolean success,
            long tick,
            long nanoTime,
            net.minecraft.server.MinecraftServer server) {
        String debugJob = com.ctux.ae2craftingtime.core.DebugHub.job(scope);
        var highlightKeys =
                scope == null ? Set.<ProfileKey>of() : session.profiler.scopedKeys(scope);
        var owner = session.profiler.jobOwner(scope).orElse(null);
        session.accuracy.finish(
                scope,
                success
                        && isEnabled()
                        && ServerOptionsRuntime.enabled(
                                com.ctux.ae2craftingtime.core.OptionFeature.ACCURACY_RECORDING),
                tick,
                nanoTime);
        session.profiler.clearPending(scope);
        releaseScope(scope, server);
        // Identical outputs on another CPU/network still need red: only clear
        // and forget keys with no remaining live tracking.
        var releasable =
                highlightKeys.stream()
                        .filter(key -> key != null && !session.profiler.hasActiveOutput(key, owner))
                        .toList();
        // Finished and cancelled targets must never return after a reload:
        // forget their provider fallback and their click records as well as
        // their statuses, so stale chat links expire instead of highlighting
        // a replacement block or recreating red.
        if (!releasable.isEmpty()) {
            if (owner == null) ProviderLocateRecords.removeStarts(releasable);
            else ProviderLocateRecords.removeStarts(releasable, owner);
            if (owner == null) ProviderLocateRecords.removeRecordsForKeys(releasable);
            else ProviderLocateRecords.removeRecordsForKeys(releasable, owner);
        }
        if (debugJob != null)
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                    () ->
                            com.ctux.ae2craftingtime.core.DebugEvent.of(
                                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                                    com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                                    success
                                            ? com.ctux.ae2craftingtime.core.DebugEvent.Kind
                                                    .JOB_FINISHED
                                            : com.ctux.ae2craftingtime.core.DebugEvent.Kind
                                                    .JOB_CANCELLED,
                                    debugJob,
                                    null,
                                    success
                                            ? com.ctux.ae2craftingtime.core.DebugEvent.Outcome
                                                    .COMPLETED
                                            : com.ctux.ae2craftingtime.core.DebugEvent.Outcome
                                                    .CANCELLED));
        com.ctux.ae2craftingtime.core.DebugHub.endJob(scope);
    }

    private static void releaseScope(Object scope, net.minecraft.server.MinecraftServer server) {
        ProviderStartTracker.clear(scope);
        session.chance.clear(scope);
        CorePresentationSink.clearWarnings(scope);
        IssueService.finish(scope);
        CorePresentationSink.clearScope(scope, server);
    }

    /** Ends tracking when the addon has no active world; failure drops the accuracy sample. */
    public static void discardJobWithoutClock(Object scope) {
        finishJob(scope, false, 0, 0, null);
    }

    /** Replays only live reconciled warning plates; the next CPU tick refreshes them. */
    public static void resyncPlatesForPlayer(net.minecraft.server.level.ServerPlayer player) {
        if (player != null && isEnabled()) CorePresentationSink.resync(player);
    }

    static String dimensionFromNetworkId(String networkId) {
        return GridNetworkIds.dimensionFromNetworkId(networkId);
    }

    public static Optional<ProfileStats> stats(AEKey what) {
        if (what == null || !isEnabled()) {
            return Optional.empty();
        }
        return session.profiler.stats(key(what));
    }

    public static Optional<ProfileStats> stats(ProfileKey key) {
        if (key == null || !isEnabled()) {
            return Optional.empty();
        }
        return session.profiler.stats(key);
    }

    public static Optional<TtcAccuracyStats> accuracy(ProfileKey key) {
        if (key == null || !isEnabled()) {
            return Optional.empty();
        }
        return ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.ACCURACY_RECORDING)
                ? session.accuracy.stats(key)
                : Optional.empty();
    }

    public static OptionalLong waitingTicks(ProfileKey key, Object scope, long tick) {
        if (key == null
                || !isEnabled()
                || session.profiler.isSuspended(scope)
                || !ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.WAITING_TRACKING)) {
            return OptionalLong.empty();
        }
        var live = session.profiler.waitingTicks(key, scope, tick);
        return live.isPresent() || session.profiler.ignoreRemembered(scope)
                ? live
                : session.profiler.rememberedWaitingTicks(key, tick);
    }

    public static void updateCapacity(
            Object scope, int usedParallelSlots, int totalParallelSlots, long tick) {
        if (isEnabled()) {
            session.profiler.updateCapacity(scope, usedParallelSlots, totalParallelSlots, tick);
        }
    }

    public static Optional<StatsEntry> entry(ProfileKey lookupKey, ProfileKey displayKey) {
        return entry(lookupKey, displayKey, null, 0);
    }

    public static Optional<StatsEntry> entry(
            ProfileKey lookupKey, ProfileKey displayKey, Object scope, long tick) {
        return stats(lookupKey)
                .map(
                        stats -> {
                            var stall =
                                    scope == null
                                            ? Optional.<StallDiagnostic>empty()
                                            : session.profiler.stall(lookupKey, scope, tick);
                            if (stall.isEmpty() && !session.profiler.ignoreRemembered(scope)) {
                                stall = session.profiler.rememberedStall(lookupKey);
                            }
                            return new StatsEntry(displayKey, stats, accuracy(lookupKey), stall);
                        });
    }

    public static boolean clearStats(ProfileKey key) {
        if (key == null || !isEnabled()) {
            return false;
        }
        var current = session;
        var cleared = current.profiler.clearSamples(key);
        current.accuracy.clear(key);
        if (cleared && current.savedData != null) {
            if (ServerOptionsRuntime.enabled(
                    com.ctux.ae2craftingtime.core.OptionFeature.SAVE_HISTORY))
                current.savedData.updateSamples(current.profiler.takeChangedSamples());
        }
        return cleared;
    }

    public static boolean trackingEnabled(Object scope) {
        return ServerOptionsRuntime.enabled(com.ctux.ae2craftingtime.core.OptionFeature.PROFILING)
                && ServerOptionsRuntime.scopeEnabled(scope);
    }

    private static boolean isEnabled() {
        var enabled =
                ServerOptionsRuntime.enabled(com.ctux.ae2craftingtime.core.OptionFeature.PROFILING);
        session.profiler.setEnabled(enabled);
        return enabled;
    }

    public static ProfileKey key(AEKey key) {
        return new ProfileKey(key.getId().toString());
    }

    public static ProfileKey key(String networkId, AEKey key) {
        return new ProfileKey(networkId, key.getId().toString());
    }

    public static String networkId(IGrid grid) {
        if (grid == null || grid.getPivot() == null) {
            return "";
        }
        var dimensionId = ProfilerPlatform.dimension(grid.getPivot().getLevel());
        var controllerAnchors = new java.util.ArrayList<net.minecraft.core.BlockPos>();
        for (var controller : grid.getMachines(ControllerBlockEntity.class)) {
            controllerAnchors.add(controller.getBlockPos());
        }
        return controllerAnchors.isEmpty()
                ? dimensionId + "|" + IssueService.controllerlessId(grid)
                : GridNetworkIds.fromControllers(dimensionId, controllerAnchors);
    }

    public static void load(Ae2CraftingTimeSavedData data) {
        var config = ServerOptionsRuntime.current();
        session = new Session(config.maxSamples(), config.outlierMultiplier(), data);
        session.profiler.configure(config);
        session.profiler.loadSamples(data.samples());
        ProviderStartTracker.clearAll();
        ProviderLocateRecords.clearAll();
        CorePresentationSink.clearAllWarnings();
        IssueService.clear();
        CorePresentationSink.clearAll();
        ProviderLocateRecords.restoreStarts(data.providerStarts());
        ProviderLocateRecords.restoreRecords(data.providerRecords());
        session.profiler.restoreStatuses(data.statuses());
        var migrated = session.profiler.snapshotSamples();
        if (!migrated.equals(data.samples())) {
            if (ServerOptionsRuntime.enabled(
                    com.ctux.ae2craftingtime.core.OptionFeature.SAVE_HISTORY))
                data.replaceFrom(migrated);
        }
        RECOVERY.ready(ServerOptionsRuntime.server());
    }

    private static boolean reasonEnabled(CraftingBlockReason reason) {
        if (reason == null) return false;
        var feature =
                switch (reason) {
                    case NO_PROVIDER ->
                            com.ctux.ae2craftingtime.core.OptionFeature.NO_PROVIDER_DETECTION;
                    case NO_POWER -> com.ctux.ae2craftingtime.core.OptionFeature.NO_POWER_DETECTION;
                    case NO_TARGET ->
                            com.ctux.ae2craftingtime.core.OptionFeature.NO_TARGET_DETECTION;
                    case NO_CHANNEL ->
                            com.ctux.ae2craftingtime.core.OptionFeature.NO_CHANNEL_DETECTION;
                    case INPUT_BLOCKED, LOCKED ->
                            com.ctux.ae2craftingtime.core.OptionFeature.INPUT_BLOCKED_DETECTION;
                };
        return ServerOptionsRuntime.enabled(feature);
    }

    public static void configure(com.ctux.ae2craftingtime.core.ServerConfig config) {
        session.profiler.configure(config);
        session.accuracy.configure(config.maxSamples());
        if (!ProfilerPlatform.EXTERNAL_JOBS) {
            isEnabled();
            session.profiler.removeJobEstimates(scope -> !ServerOptionsRuntime.scopeEnabled(scope));
            return;
        }
        var server = recoveryServer();
        for (var scope : session.profiler.externalJobScopes()) {
            if (!trackingEnabled(scope)) {
                finishJob(
                        scope,
                        false,
                        server == null ? 0 : server.overworld().getGameTime(),
                        0,
                        server);
            }
        }
        isEnabled();
        for (var scope :
                session.profiler.clearDisabledScopes(
                        scope -> !ServerOptionsRuntime.scopeEnabled(scope))) {
            ProviderStartTracker.clear(scope);
            session.chance.clear(scope);
        }
    }

    private static String displayNameOf(AEKey key) {
        try {
            return key.getDisplayName().getString();
        } catch (Exception ignored) {
            return key.getId().toString();
        }
    }

    private static ProfileUnit unit(AEKey key) {
        return AeKeyAmounts.unit(key);
    }

    private static long normalizeAmount(AEKey key, long amount) {
        return AeKeyAmounts.normalize(key, amount);
    }

    private ProfilerBridge() {}
}
