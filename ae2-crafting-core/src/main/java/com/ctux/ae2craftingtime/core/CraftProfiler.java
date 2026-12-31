package com.ctux.ae2craftingtime.core;

import com.ctux.ae2craftingtime.core.internal.samples.SampleHistory;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class CraftProfiler {
    private final SampleHistory history;
    private final JobTracking jobs = new JobTracking();
    private final DelayTracker delays = new DelayTracker();
    private final OutputStatusHistory statuses = new OutputStatusHistory();
    private static final Object DEFAULT_SCOPE = new Object();
    private long minimumDelayTicks = 200L;
    private double typicalDurationMultiplier = 2.0;
    private final Map<Object, Map<ProfileKey, PendingCrafts>> pending = new IdentityHashMap<>();
    private final Map<ProfileKey, Set<Object>> pendingScopes = new HashMap<>();
    private final Map<ProfileKey, Set<Object>> waitingScopes = new HashMap<>();
    // Names are needed only while a CPU could still report this output in a warning.
    private final Map<ProfileKey, String> displayNames = new HashMap<>();
    private final Map<Object, Map<ProfileKey, Long>> lastProgressTicks = new IdentityHashMap<>();
    private final Map<Object, CapacityState> capacities = new IdentityHashMap<>();
    private final Map<Object, WaitingState> waiting = new IdentityHashMap<>();
    private final Set<Object> suspended = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> ignoreRemembered = Collections.newSetFromMap(new IdentityHashMap<>());
    private final MissingProviderTracker<Object> missingProviders = new MissingProviderTracker<>();
    private final DispatchPowerTracker dispatchPower = new DispatchPowerTracker();
    private final ProviderDispatchTracker providerDispatch = new ProviderDispatchTracker();
    private boolean enabled = true;

    public CraftProfiler(int maxSamples) {
        this(maxSamples, 4.0);
    }

    public CraftProfiler(int maxSamples, double outlierMultiplier) {
        history = new SampleHistory(maxSamples, outlierMultiplier, this::hasPending);
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) statuses.markDirty();
        this.enabled = enabled;
        missingProviders.setEnabled(enabled);
        dispatchPower.setEnabled(enabled);
        providerDispatch.setEnabled(enabled);
        if (!enabled) {
            pending.clear();
            pendingScopes.clear();
            waitingScopes.clear();
            displayNames.clear();
            lastProgressTicks.clear();
            capacities.clear();
            waiting.clear();
            history.resetIntervals();
            jobs.clear();
            delays.clear();
            statuses.clear();
        }
    }

    public void configure(ServerConfig config) {
        history.configure(config);
        minimumDelayTicks = config.minimumNoProgressSeconds() * 20L;
        typicalDurationMultiplier = config.typicalDurationMultiplier();
        delays.configure(config.features().enabled(OptionFeature.DELAYED_DETECTION));
    }

    public void observeProviders(
            Object scope, Object pattern, Map<ProfileKey, Long> outputs, boolean hasProvider) {
        missingProviders.observe(scope, pattern, outputs, hasProvider);
    }

    public Set<ProfileKey> missingProviderOutputs(Object scope, Predicate<Object> hasProvider) {
        return missingProviders.missingOutputs(scope, hasProvider);
    }

    public void observeDispatchPower(
            Object scope,
            Object pattern,
            Map<ProfileKey, Long> outputs,
            double required,
            double extracted,
            long tick) {
        dispatchPower.observe(scope, pattern, outputs, required, extracted, tick);
    }

    public void observeProviderDispatch(
            Object scope,
            Object pattern,
            Map<ProfileKey, Long> outputs,
            CraftingBlockReason reason,
            long tick) {
        providerDispatch.observe(scope, pattern, outputs, reason, tick);
    }

    public Map<ProfileKey, CraftingBlockReason> blockReasons(
            Object scope, long tick, Set<ProfileKey> missing) {
        if (suspended.contains(scope)) return Map.of();
        var reasons = new HashMap<>(providerDispatch.reasons(scope, tick));
        reasons.putAll(dispatchPower.reasons(scope, tick, missing));
        return reasons;
    }

    public void startWaiting(Object scope, Iterable<ProfileKey> keys, long tick) {
        if (!enabled || scope == null || keys == null) {
            return;
        }

        statuses.markDirty();
        removeWaiting(scope);
        missingProviders.clear(scope);
        suspended.remove(scope);
        ignoreRemembered.remove(scope);
        dispatchPower.clear(scope);
        providerDispatch.clear(scope);
        // A new job starts a fresh delayed-notification episode.
        delays.clear(scope);
        var waitingKeys = new HashSet<ProfileKey>();
        for (var key : keys) {
            if (key != null) {
                waitingKeys.add(key);
            }
        }
        if (waitingKeys.isEmpty()) {
            waiting.remove(scope);
        } else {
            waiting.put(scope, new WaitingState(tick, waitingKeys));
            for (var key : waitingKeys) index(waitingScopes, key, scope);
        }
    }

    public OptionalLong waitingTicks(ProfileKey key, Object scope, long tick) {
        if (suspended.contains(scope)) return OptionalLong.empty();
        var state = waiting.get(scope);
        return key != null && state != null && state.keys.contains(key)
                ? OptionalLong.of(Math.max(0, tick - state.acceptedAtTick))
                : OptionalLong.empty();
    }

    public void start(ProfileKey key, long amount, ProfileUnit unit, long tick) {
        start(key, DEFAULT_SCOPE, amount, unit, tick);
    }

    public void start(ProfileKey key, Object scope, long amount, ProfileUnit unit, long tick) {
        start(key, scope, amount, unit, tick, null);
    }

    public void start(
            ProfileKey key, Object scope, long amount, ProfileUnit unit, long tick, String name) {
        if (!enabled || amount <= 0) {
            return;
        }
        history.advanceTick(key, tick);
        // Fresh live observations supersede any remembered status for the key.
        statuses.forgetStatus(key);
        var waitingState = waiting.get(scope);
        if (waitingState != null && waitingState.keys.remove(key)) {
            statuses.markDirty();
            unindex(waitingScopes, key, scope);
            if (waitingState.keys.isEmpty()) waiting.remove(scope);
        }
        pending.computeIfAbsent(scope, ignored -> new HashMap<>())
                .computeIfAbsent(key, ignored -> new PendingCrafts())
                .start(amount);
        index(pendingScopes, key, scope);
        if (name != null && !name.isBlank()) displayNames.put(key, name);
        lastProgressTicks.computeIfAbsent(scope, ignored -> new HashMap<>()).putIfAbsent(key, tick);
        history.start(key, unit, tick);
    }

    public boolean complete(ProfileKey key, long amount, long tick) {
        return complete(key, DEFAULT_SCOPE, amount, tick);
    }

    public boolean complete(ProfileKey key, Object scope, long amount, long tick) {
        return complete(key, scope, amount, tick, false);
    }

    public boolean completeDispatched(ProfileKey key, Object scope, long amount, long tick) {
        return complete(key, scope, amount, tick, true);
    }

    private boolean complete(
            ProfileKey key, Object scope, long amount, long tick, boolean requireDispatch) {
        if (!enabled || amount <= 0) {
            return false;
        }

        var jobEstimate = jobs.jobEstimate(scope).orElse(null);
        var graphMatched =
                !requireDispatch && jobEstimate != null && jobEstimate.complete(key, amount);

        var scopedPending = pending.get(scope);
        var queue = scopedPending == null ? null : scopedPending.get(key);
        if (queue == null) {
            return graphMatched;
        }

        history.advanceTick(key, tick);
        long consumedTotal = queue.complete(amount);
        if (queue.isEmpty()) {
            removePendingOutput(scope, key, scopedPending);
        } else {
            lastProgressTicks.get(scope).put(key, tick);
        }

        if (requireDispatch && jobEstimate != null) {
            jobEstimate.complete(key, consumedTotal);
        }
        history.recordCompleted(key, consumedTotal, tick);
        statuses.forgetStatus(key);
        return true;
    }

    /** Retracts cancelled, unfinished output from the newest starts; it never records a sample. */
    public long withdraw(ProfileKey key, Object scope, long amount) {
        if (!enabled || key == null || scope == null || amount <= 0) return 0;
        var scoped = pending.get(scope);
        var queue = scoped == null ? null : scoped.get(key);
        if (queue == null) return 0;
        long withdrawn = queue.withdraw(amount);
        if (queue.isEmpty()) {
            removePendingOutput(scope, key, scoped);
            if (!hasPending(key)) {
                history.discardEmptyInterval(key);
            }
        }
        return withdrawn;
    }

    /** Completes an output whose CPU scope changed during a chunk reload. */
    public boolean completeUniquePending(ProfileKey key, long amount, long tick) {
        if (key == null || amount <= 0) return false;
        var scopes = pendingScopes.getOrDefault(key, Set.of());
        if (scopes.size() != 1) return false;
        var onlyScope = scopes.iterator().next();
        if (onlyScope == null || jobs.tracksExternalJob(onlyScope)) return false;
        return complete(key, onlyScope, amount, tick);
    }

    public boolean flushCompletedSamples() {
        return history.flushCompletedSamples();
    }

    /**
     * Every output the scope still tracks, including delayed notifications awaiting a clear after
     * the final output has returned. Snapshot before {@link #clearPending} so finish and cancel
     * paths can tell clients to drop their highlight plates.
     */
    public Set<ProfileKey> scopedKeys(Object scope) {
        if (scope == null) {
            return Set.of();
        }
        var keys = new HashSet<ProfileKey>();
        var waitingState = waiting.get(scope);
        if (waitingState != null) {
            keys.addAll(waitingState.keys);
        }
        var scopedPending = pending.get(scope);
        if (scopedPending != null) {
            keys.addAll(scopedPending.keySet());
        }
        delays.collectKeys(scope, keys);
        return Set.copyOf(keys);
    }

    /** Keep outstanding work while removing only this job's deliberate-pause diagnostics. */
    public boolean setSuspended(Object scope, boolean pause, long tick) {
        if (scope == null || suspended.contains(scope) == pause) return false;
        if (pause) {
            suspended.add(scope);
        } else {
            suspended.remove(scope);
            var progress = lastProgressTicks.get(scope);
            if (progress != null) progress.replaceAll((key, old) -> tick);
            var waitingState = waiting.get(scope);
            if (waitingState != null) waiting.put(scope, new WaitingState(tick, waitingState.keys));
        }
        statuses.markDirty();
        ignoreRemembered.add(scope);
        missingProviders.clear(scope);
        dispatchPower.clear(scope);
        providerDispatch.clear(scope);
        capacities.remove(scope);
        delays.clear(scope);
        return true;
    }

    public boolean isSuspended(Object scope) {
        return suspended.contains(scope);
    }

    public boolean ignoreRemembered(Object scope) {
        return ignoreRemembered.contains(scope);
    }

    public void clearPending(Object scope) {
        clearPending(scope, true);
    }

    /** Drop the old CPU identity without invalidating saved diagnostics for the reloaded job. */
    public void detach(Object scope) {
        clearPending(scope, false);
    }

    private void clearPending(Object scope, boolean finished) {
        suspended.remove(scope);
        ignoreRemembered.remove(scope);
        missingProviders.clear(scope);
        dispatchPower.clear(scope);
        providerDispatch.clear(scope);
        var removed = pending.remove(scope);
        lastProgressTicks.remove(scope);
        capacities.remove(scope);
        removeWaiting(scope);
        jobs.clear(scope);
        delays.clear(scope);
        if (removed == null) {
            return;
        }
        for (var key : removed.keySet()) {
            unindex(pendingScopes, key, scope);
            if (!hasPending(key)) {
                if (finished) statuses.forgetStatus(key);
                history.discardEmptyInterval(key);
            }
        }
    }

    /** Drop disabled scopes at configuration time, even while their CPU is unloaded. */
    public Set<Object> clearDisabledScopes(Predicate<Object> disabled) {
        var scopes = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        scopes.addAll(pending.keySet());
        scopes.addAll(waiting.keySet());
        jobs.collectScopes(scopes);
        scopes.removeIf(scope -> !disabled.test(scope));
        for (var scope : scopes) clearPending(scope);
        return Collections.unmodifiableSet(scopes);
    }

    public void updateCapacity(
            Object scope, int usedParallelSlots, int totalParallelSlots, long tick) {
        // Idle CPUs also report every tick. Never keep a cluster alive just for its slot count.
        if (!enabled
                || scope == null
                || totalParallelSlots <= 0
                || suspended.contains(scope)
                || !pending.containsKey(scope)) {
            return;
        }
        capacities.put(
                scope,
                new CapacityState(
                        Math.max(0, Math.min(usedParallelSlots, totalParallelSlots)),
                        totalParallelSlots,
                        tick));
    }

    public Optional<StallDiagnostic> stall(ProfileKey key, Object scope, long tick) {
        if (!delays.enabled() || suspended.contains(scope)) return Optional.empty();
        var scopedPending = pending.get(scope);
        var queue = scopedPending == null ? null : scopedPending.get(key);
        var stats = stats(key);
        if (queue == null || stats.isEmpty()) {
            return Optional.empty();
        }

        var lastProgress = lastProgressTicks.get(scope).get(key);
        var idleTicks = Math.max(0, tick - lastProgress);
        var typicalTicks = stats.get().averageDurationTicks();
        var delayedAfter =
                Math.max(
                        minimumDelayTicks,
                        (long) Math.ceil(typicalTicks * typicalDurationMultiplier));
        if (idleTicks < delayedAfter) {
            return Optional.empty();
        }

        var capacity = capacities.get(scope);
        var capacityIsFresh = capacity != null && tick - capacity.tick <= 20;
        return Optional.of(
                new StallDiagnostic(
                        idleTicks,
                        typicalTicks,
                        queue.size(),
                        capacityIsFresh ? capacity.usedParallelSlots : 0,
                        capacityIsFresh ? capacity.totalParallelSlots : 0));
    }

    public void setJobOwner(Object scope, UUID owner) {
        if (scope == null || !enabled) {
            return;
        }
        jobs.setOwner(scope, owner);
        delays.clear(scope);
    }

    public void setJobEstimate(Object scope, CraftingJobEstimate estimate) {
        jobs.setJobEstimate(scope, estimate);
    }

    public Optional<CraftingJobEstimate> jobEstimate(Object scope) {
        return jobs.jobEstimate(scope);
    }

    public void setExternalJobEstimate(Object scope, CraftingJobEstimate estimate) {
        jobs.setExternalJobEstimate(scope, estimate);
    }

    public boolean tracksExternalJob(Object scope) {
        return jobs.tracksExternalJob(scope);
    }

    public List<Object> externalJobScopes() {
        return jobs.externalJobScopes();
    }

    public void removeJobEstimate(Object scope) {
        jobs.removeJobEstimate(scope);
    }

    public void removeJobEstimates(Predicate<Object> disabledScope) {
        jobs.removeJobEstimates(disabledScope);
    }

    public void rebindJobEstimate(Object previousScope, Object currentScope) {
        jobs.rebindJobEstimate(previousScope, currentScope);
    }

    public Optional<TtcEstimate> remainingJobEstimate(
            Object scope, BiFunction<ProfileKey, Long, Optional<TtcEstimate>> estimate) {
        return remainingJobEstimate(scope, estimate, Set.of());
    }

    public Optional<TtcEstimate> remainingJobEstimate(
            Object scope,
            BiFunction<ProfileKey, Long, Optional<TtcEstimate>> estimate,
            Set<ProfileKey> blocked) {
        if (suspended.contains(scope)) return Optional.empty();
        var jobEstimate = jobs.jobEstimate(scope).orElse(null);
        if (jobEstimate == null) return Optional.empty();

        return jobEstimate.remainingEstimate(
                (key, amount) -> {
                    var result = estimate.apply(key, amount);
                    return result.map(value -> adjustReliability(value, key, scope, blocked));
                });
    }

    private TtcEstimate adjustReliability(
            TtcEstimate value, ProfileKey key, Object scope, Set<ProfileKey> blocked) {
        boolean reliable =
                value.reliable() && !blocked.contains(key) && waitingTicks(key, scope, 0).isEmpty();
        return new TtcEstimate(value.durationMs(), reliable);
    }

    public Optional<UUID> jobOwner(Object scope) {
        if (scope == null || !enabled) {
            return Optional.empty();
        }
        return Optional.ofNullable(jobs.owner(scope));
    }

    public record DelayedEvent(ProfileKey key, StallDiagnostic diagnostic) {}

    /**
     * Returns outputs that newly transitioned to DELAYED since the last poll. Each delayed output
     * is reported once per delayed episode; progress that clears the stall makes a later transition
     * eligible again. Keys that leave the delayed set are stashed for {@link #pollResolvedDelayed}
     * so the server can explicitly clear their highlight while the craft runs.
     */
    public List<DelayedEvent> pollNewlyDelayed(Object scope, long tick) {
        return pollNewlyDelayed(scope, tick, delayedDiagnostics(scope, tick));
    }

    /** Consume the same live evidence used for this CPU's warning plates. */
    public List<DelayedEvent> pollNewlyDelayed(
            Object scope, long tick, Map<ProfileKey, StallDiagnostic> currentlyDelayed) {
        if (!enabled || !delays.enabled() || scope == null || suspended.contains(scope)) {
            return List.of();
        }
        return delays.pollNewlyDelayed(scope, tick, currentlyDelayed, statuses);
    }

    /**
     * Drains outputs whose stall cleared since the last {@link #pollNewlyDelayed} poll while the
     * scope still runs. Each key is reported once; a later delayed transition re-arms it. Empty
     * when the scope is unknown or nothing resolved.
     */
    public List<ProfileKey> pollResolvedDelayed(Object scope) {
        return delays.pollResolvedDelayed(scope);
    }

    /**
     * Whether any scope still reports the key as delayed (not yet resolved). Used to keep an
     * identical output's plate when one CPU/network finishes or recovers while another still needs
     * red.
     */
    public boolean isDelayed(ProfileKey key) {
        return delays.isDelayed(key);
    }

    public Set<ProfileKey> delayedKeys(Object scope) {
        return delays.delayedKeys(scope);
    }

    /** Current stall evidence, independent of whether chat notification was polled. */
    public Set<ProfileKey> liveDelayedKeys(Object scope, long tick) {
        return Set.copyOf(delayedDiagnostics(scope, tick).keySet());
    }

    public Map<ProfileKey, StallDiagnostic> delayedDiagnostics(Object scope, long tick) {
        if (!enabled || scope == null || suspended.contains(scope)) return Map.of();
        var live = new HashMap<ProfileKey, StallDiagnostic>();
        for (var key : pending.getOrDefault(scope, Map.of()).keySet()) {
            stall(key, scope, tick).ifPresent(value -> live.put(key, value));
        }
        return live;
    }

    public void rememberStatus(PersistedOutputStatus status) {
        statuses.rememberStatus(status);
    }

    public void rememberBlockReason(ProfileKey key, CraftingBlockReason reason, long tick) {
        statuses.rememberBlockReason(key, reason, tick);
    }

    /**
     * Snapshot remembered statuses plus currently waiting keys for the world save. Live data always
     * wins on display; this is only the fallback shown after a reload until fresh observations
     * arrive.
     */
    public Optional<List<PersistedOutputStatus>> takeChangedStatuses() {
        return statuses.takeChangedStatuses(waiting.values());
    }

    public List<PersistedOutputStatus> snapshotStatuses() {
        return statuses.snapshotStatuses(waiting.values());
    }

    public void restoreStatuses(List<PersistedOutputStatus> statuses) {
        this.statuses.restoreStatuses(statuses);
    }

    /**
     * Remembered DELAYED diagnostic for display when no live pending exists for the key. Live
     * observations always win: any pending craft means the live stall check (or its absence) is
     * authoritative.
     */
    public Optional<StallDiagnostic> rememberedStall(ProfileKey key) {
        if (!enabled || !delays.enabled()) return Optional.empty();
        return statuses.rememberedStall(key, hasPending(key));
    }

    public OptionalLong rememberedWaitingTicks(ProfileKey key, long tick) {
        return statuses.rememberedWaitingTicks(key, tick, hasPending(key));
    }

    public Map<ProfileKey, CraftingBlockReason> rememberedReasons() {
        return rememberedReasons(null);
    }

    public Map<ProfileKey, CraftingBlockReason> rememberedReasons(Object liveScope) {
        if (suspended.contains(liveScope) || ignoreRemembered.contains(liveScope)) return Map.of();
        return statuses.rememberedReasons(liveScope == null ? null : pending.get(liveScope));
    }

    public String displayName(ProfileKey key) {
        return key == null ? "?" : displayNames.getOrDefault(key, key.outputId());
    }

    public boolean hasPending(ProfileKey key) {
        return key != null && pendingScopes.containsKey(key);
    }

    /** Includes jobs waiting for their first dispatch; null owner checks every job. */
    public boolean hasActiveOutput(ProfileKey key, UUID owner) {
        if (key == null) return false;
        for (var scope : pendingScopes.getOrDefault(key, Set.of())) {
            if (owner == null || owner.equals(jobs.owner(scope))) return true;
        }
        for (var scope : waitingScopes.getOrDefault(key, Set.of())) {
            if (owner == null || owner.equals(jobs.owner(scope))) return true;
        }
        return false;
    }

    public Optional<ProfileStats> stats(ProfileKey key) {
        return history.stats(key);
    }

    public boolean clearSamples(ProfileKey key) {
        var cleared = history.clearSamples(key);
        statuses.forgetStatus(key);
        pending.values().forEach(scoped -> scoped.remove(key));
        pending.values().removeIf(Map::isEmpty);
        capacities.keySet().retainAll(pending.keySet());
        pendingScopes.remove(key);
        forgetInactiveName(key);
        lastProgressTicks.values().forEach(scoped -> scoped.remove(key));
        lastProgressTicks.values().removeIf(Map::isEmpty);
        delays.forget(key);
        return cleared;
    }

    /** For CPUs that report a whole completed job instead of individual dispatches. */
    public void recordJob(ProfileKey key, ProfileUnit unit, long amount, long elapsedNanos) {
        if (enabled && amount > 0 && elapsedNanos > 0) {
            history.recordJob(key, unit, amount, elapsedNanos);
        }
    }

    public long remainingSeconds(ProfileKey key, long amount, long elapsedNanos) {
        var profile = stats(key).orElse(null);
        if (profile == null) return -1L;

        double totalSeconds = amount / profile.amountPerSecond();
        double elapsedSeconds = elapsedNanos / 1_000_000_000d;
        return Math.max(0L, (long) Math.ceil(totalSeconds - elapsedSeconds));
    }

    public List<PersistedOutputSamples> snapshotSamples() {
        return history.snapshotSamples();
    }

    /**
     * Empty sample lists are deletions. Independent of interval flush and stats-cache invalidation.
     */
    public List<PersistedOutputSamples> takeChangedSamples() {
        return history.takeChangedSamples();
    }

    public void loadSamples(List<PersistedOutputSamples> persisted) {
        history.loadSamples(persisted);
        suspended.clear();
        ignoreRemembered.clear();
        statuses.markDirty();
        statuses.clear();
        missingProviders.clear();
        dispatchPower.clear();
        providerDispatch.clear();
        pending.clear();
        pendingScopes.clear();
        waitingScopes.clear();
        displayNames.clear();
        lastProgressTicks.clear();
        capacities.clear();
        waiting.clear();
        jobs.clear();
        delays.clear();
    }

    private static void index(Map<ProfileKey, Set<Object>> index, ProfileKey key, Object scope) {
        index.computeIfAbsent(key, ignored -> Collections.newSetFromMap(new IdentityHashMap<>()))
                .add(scope);
    }

    private void unindex(Map<ProfileKey, Set<Object>> index, ProfileKey key, Object scope) {
        var scopes = index.get(key);
        scopes.remove(scope);
        if (scopes.isEmpty()) {
            index.remove(key);
            forgetInactiveName(key);
        }
    }

    private void forgetInactiveName(ProfileKey key) {
        if (!pendingScopes.containsKey(key) && !waitingScopes.containsKey(key)) {
            displayNames.remove(key);
        }
    }

    private void removeWaiting(Object scope) {
        var state = waiting.remove(scope);
        if (state != null) {
            statuses.markDirty();
            for (var key : state.keys) unindex(waitingScopes, key, scope);
        }
    }

    private void removePendingOutput(
            Object scope, ProfileKey key, Map<ProfileKey, PendingCrafts> scoped) {
        scoped.remove(key);
        unindex(pendingScopes, key, scope);
        lastProgressTicks.get(scope).remove(key);
        if (scoped.isEmpty()) {
            pending.remove(scope);
            capacities.remove(scope);
            lastProgressTicks.remove(scope);
        }
    }

    private record CapacityState(int usedParallelSlots, int totalParallelSlots, long tick) {}

    record WaitingState(long acceptedAtTick, Set<ProfileKey> keys) {}
}
