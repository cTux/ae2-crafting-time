package com.ctux.ae2craftingtime.core;

import java.util.*;
import java.util.function.Function;

/** One logical server grid. Live identities survive eviction until the warning clears. */
public final class IssueHistory {
    public static final int LIMIT = 100;
    public static final int PAGE_SIZE = 10;
    public enum Filter { ALL, ACTIVE, RESOLVED }
    public record Fault(String output, String reason) {}
    public record Detail(String name, String dimension, List<Long> positions) {
        public Detail {
            positions = List.copyOf(positions);
        }
    }
    public record Entry(UUID id, long tick, Fault fault, Detail detail, boolean active) {
        Entry resolved() {
            return new Entry(id, tick, fault, detail, false);
        }
    }
    public record Page(int index, int total, List<Entry> rows) {}

    private final List<Entry> entries = new ArrayList<>();
    private final Map<Object, Map<Fault, UUID>> live = new IdentityHashMap<>();

    public void poll(Object scope, long tick, Collection<Fault> faults, Function<Fault, Detail> lookup) {
        var previous = live.remove(scope);
        if (previous == null) previous = new HashMap<>();
        var next = new HashMap<Fault, UUID>();
        for (var fault : faults) {
            var id = previous.remove(fault);
            if (id == null) {
                id = UUID.randomUUID();
                int index = 0;
                while (index < entries.size() && entries.get(index).tick() > tick) index++;
                entries.add(index, new Entry(id, tick, fault, lookup.apply(fault), true));
                trim();
            }
            next.put(fault, id);
        }
        if (!next.isEmpty()) live.put(scope, next);
        resolve(previous.values());
    }

    public void finish(Object scope) {
        var ended = live.remove(scope);
        if (ended != null) resolve(ended.values());
    }

    private void resolve(Collection<UUID> ids) {
        if (!ids.isEmpty()) entries.replaceAll(e -> ids.contains(e.id()) ? e.resolved() : e);
    }

    private void trim() {
        if (entries.size() > LIMIT) entries.subList(LIMIT, entries.size()).clear();
    }

    public List<Entry> snapshot() {
        return List.copyOf(entries);
    }

    public void restore(List<Entry> saved) {
        var seen = new HashSet<UUID>();
        entries.forEach(e -> seen.add(e.id()));
        for (var entry : saved) {
            if (seen.add(entry.id())) entries.add(entry.resolved());
        }
        entries.sort(Comparator.comparingLong(Entry::tick).reversed());
        trim();
    }

    public record Target(String output, String dimension, List<Long> positions) {}

    /** Validate saved hints against the current world and reply to this viewer only. */
    public <P> boolean locate(P viewer, UUID id, String dimension, java.util.function.LongPredicate valid,
            java.util.function.BiConsumer<P, Target> reply) {
        for (var entry : entries) {
            if (!entry.id().equals(id) || !entry.detail().dimension().equals(dimension)) continue;
            var targets = entry.detail().positions().stream().filter(p -> valid.test(p)).toList();
            if (targets.isEmpty()) return false;
            reply.accept(viewer, new Target(entry.fault().output(), dimension, targets));
            return true;
        }
        return false;
    }

    private List<Entry> matching(Filter filter) {
        return entries.stream().filter(e -> switch (filter) {
            case ALL -> true;
            case ACTIVE -> e.active();
            case RESOLVED -> !e.active();
        }).toList();
    }

    /** Like page, but index is the first visible row in the filtered history. */
    public Page window(Filter filter, int requested) {
        var matching = matching(filter);
        int start = Math.max(0, Math.min(requested, matching.size() - PAGE_SIZE));
        return new Page(start, matching.size(), matching.subList(start, Math.min(start + PAGE_SIZE, matching.size())));
    }

    public Page page(Filter filter, int requested) {
        var matching = matching(filter);
        int index = Math.max(0, Math.min(requested, (matching.size() - 1) / PAGE_SIZE));
        int start = index * PAGE_SIZE;
        return new Page(index, matching.size(), matching.subList(start, Math.min(start + PAGE_SIZE, matching.size())));
    }
}
