package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.*;
import com.ctux.ae2craftingtime.core.*;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public final class IssueService extends IssueStorage implements IGridService, IGridServiceProvider {
    private static final Gson JSON = new Gson();
    private record ScopeHistory(IssueHistory history, String networkId) { }
    private static final Map<Object, ScopeHistory> SCOPES = new IdentityHashMap<>();
    private final IssueHistory history = new IssueHistory();

    public IssueService(IGrid grid) {
        super(grid);
    }

    public static void register() {
        GridServices.register(IssueService.class, IssueService.class);
    }

    public static IssueHistory history(IGrid grid) {
        return grid.getService(IssueService.class).history;
    }

    static void observe(Object scope, IGrid grid, Set<ProfileKey> delayed,
            Map<ProfileKey, CraftingBlockReason> blocked, Set<ProfileKey> noSpace) {
        if (grid == null || !ServerOptionsRuntime.enabled(OptionFeature.ISSUE_HISTORY)
                || (delayed.isEmpty() && blocked.isEmpty() && noSpace.isEmpty())) {
            finish(scope);
            return;
        }
        var history = history(grid);
        bindScope(scope, history, ProfilerBridge.networkId(grid));
        var keys = new LinkedHashMap<IssueHistory.Fault, ProfileKey>();
        delayed.forEach(k -> keys.put(new IssueHistory.Fault(k.outputId(), "DELAYED"), k));
        blocked.forEach((k, r) -> keys.put(new IssueHistory.Fault(k.outputId(), r.name()), k));
        noSpace.forEach(k -> keys.put(new IssueHistory.Fault(k.outputId(), "NO_SPACE"), k));
        history.poll(scope, grid.getPivot().getLevel().getGameTime(), keys.keySet(), fault -> {
            var owner = grid.getPivot().getOwner();
            if (owner instanceof net.minecraft.world.level.block.entity.BlockEntity host) host.setChanged();
            if (owner instanceof appeng.parts.AEBasePart part && part.getHost() != null) part.getHost().markForSave();
            var key = keys.get(fault);
            var positions = ProfilerBridge.locatePositions(scope, grid, key).stream()
                    .limit(PacketLimits.MAX_HIGHLIGHT_POSITIONS).map(BlockPos::asLong).toList();
            return new IssueHistory.Detail(ProfilerBridge.displayName(key), ProfilerBridge.dimensionId(grid), positions);
        });
    }

    static void bindScope(Object scope, IssueHistory history, String networkId) {
        var previous = SCOPES.put(scope, new ScopeHistory(history, networkId));
        if (previous != null && (previous.history() != history || !previous.networkId().equals(networkId)))
            previous.history().finish(scope);
    }

    static void finish(Object scope) {
        var previous = SCOPES.remove(scope);
        if (previous != null) previous.history().finish(scope);
    }

    static void clear() {
        SCOPES.clear();
    }

    @Override void write(CompoundTag tag) {
        int i = 0;
        for (var entry : history.snapshot()) {
            tag.putByteArray(PREFIX + i++, JSON.toJson(entry).getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override void read(CompoundTag tag) {
        if (tag == null) return;
        var saved = new ArrayList<IssueHistory.Entry>();
        for (int i = 0; i < IssueHistory.LIMIT && tag.contains(PREFIX + i); i++) {
            try {
                byte[] bytes = bytes(tag, PREFIX + i);
                if (bytes.length > 32768) continue;
                var entry = JSON.fromJson(new String(bytes, StandardCharsets.UTF_8), IssueHistory.Entry.class);
                if (entry.id() != null && entry.fault().reason() != null && entry.detail().name() != null
                        && entry.detail().dimension() != null && entry.detail().positions().size() <= PacketLimits.MAX_HIGHLIGHT_POSITIONS) {
                    PacketLimits.checkedOutputId(entry.fault().output());
                    saved.add(entry);
                }
            } catch (RuntimeException malformed) {
                // Isolate a corrupt record from the rest of the grid.
            }
        }
        history.restore(saved);
    }
}
