package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.GridServices;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridService;
import com.ctux.ae2craftingtime.core.ControllerlessNetworkId;
import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.PacketLimits;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public final class IssueService extends IssueStorage implements IGridService {
    private static final Gson JSON = new Gson();

    private record ScopeHistory(IssueHistory history, String networkId) {}

    private static final Map<Object, ScopeHistory> SCOPES = new IdentityHashMap<>();
    private final IssueHistory history = new IssueHistory();
    private static final String PROFILE_ID = "ae2craftingtime:profile_grid_v1";
    private final ControllerlessNetworkId profileId = new ControllerlessNetworkId();

    static String controllerlessId(IGrid grid) {
        return grid.getService(IssueService.class).profileId.getOrCreate(() -> markDirty(grid));
    }

    private static void markDirty(IGrid grid) {
        var owner = grid.getPivot().getOwner();
        if (owner instanceof net.minecraft.world.level.block.entity.BlockEntity host)
            host.setChanged();
        if (owner instanceof appeng.parts.AEBasePart part && part.getHost() != null)
            part.getHost().markForSave();
    }

    public IssueService(IGrid grid) {
        super(grid);
    }

    @Override
    public void removeNode(IGridNode node) {
        if (node.getOwner() instanceof appeng.blockentity.crafting.CraftingBlockEntity host)
            ProfilerBridge.checkRemovedCpu(host);
    }

    public static void register() {
        GridServices.register(IssueService.class, IssueService.class);
    }

    public static IssueHistory history(IGrid grid) {
        return grid.getService(IssueService.class).history;
    }

    static void observe(
            Object scope,
            IGrid grid,
            Set<ProfileKey> delayed,
            Map<ProfileKey, CraftingBlockReason> blocked,
            Set<ProfileKey> noSpace) {
        if (grid == null
                || !ServerOptionsRuntime.enabled(OptionFeature.ISSUE_HISTORY)
                || (delayed.isEmpty() && blocked.isEmpty() && noSpace.isEmpty())) {
            finish(scope);
            return;
        }
        var history = history(grid);
        var debugBefore =
                DebugHub.enabled(DebugEvent.Side.SERVER)
                        ? history.snapshot()
                        : List.<IssueHistory.Entry>of();
        bindScope(scope, history, ProfilerBridge.networkId(grid));
        var keys = new LinkedHashMap<IssueHistory.Fault, ProfileKey>();
        delayed.forEach(k -> keys.put(new IssueHistory.Fault(k.outputId(), "DELAYED"), k));
        blocked.forEach((k, r) -> keys.put(new IssueHistory.Fault(k.outputId(), r.name()), k));
        noSpace.forEach(k -> keys.put(new IssueHistory.Fault(k.outputId(), "NO_SPACE"), k));
        history.poll(
                scope,
                grid.getPivot().getLevel().getGameTime(),
                keys.keySet(),
                fault -> {
                    markDirty(grid);
                    var key = keys.get(fault);
                    var positions =
                            ProfilerBridge.locatePositions(scope, grid, key).stream()
                                    .limit(PacketLimits.MAX_HIGHLIGHT_POSITIONS)
                                    .map(BlockPos::asLong)
                                    .toList();
                    return new IssueHistory.Detail(
                            ProfilerBridge.displayName(key),
                            ProfilerBridge.dimensionId(grid),
                            positions);
                });
        if (DebugHub.enabled(DebugEvent.Side.SERVER))
            debugTransitions(scope, debugBefore, history.snapshot());
    }

    static void bindScope(Object scope, IssueHistory history, String networkId) {
        var previous = SCOPES.put(scope, new ScopeHistory(history, networkId));
        if (previous != null
                && (previous.history() != history || !previous.networkId().equals(networkId)))
            previous.history().finish(scope);
    }

    static void finish(Object scope) {
        var previous = SCOPES.remove(scope);
        if (previous != null) {
            var before =
                    DebugHub.enabled(DebugEvent.Side.SERVER)
                            ? previous.history().snapshot()
                            : List.<IssueHistory.Entry>of();
            previous.history().finish(scope);
            if (DebugHub.enabled(DebugEvent.Side.SERVER))
                debugTransitions(scope, before, previous.history().snapshot());
        }
    }

    private static void debugTransitions(
            Object scope, List<IssueHistory.Entry> before, List<IssueHistory.Entry> after) {
        if (!DebugHub.enabled(DebugEvent.Side.SERVER)) return;
        var old = new HashMap<UUID, Boolean>();
        for (var entry : before) old.put(entry.id(), entry.active());
        int emitted = 0;
        for (var entry : after) {
            if (emitted >= 4) break;
            var was = old.get(entry.id());
            if ((was == null && entry.active()) || (Boolean.TRUE.equals(was) && !entry.active())) {
                if (entry.active()) DebugHub.bindIncident(entry.id(), scope);
                var kind =
                        entry.active()
                                ? DebugEvent.Kind.INCIDENT_OPENED
                                : DebugEvent.Kind.INCIDENT_RESOLVED;
                var outcome =
                        entry.active() ? DebugEvent.Outcome.STALLED : DebugEvent.Outcome.RECOVERED;
                DebugHub.emit(
                        DebugEvent.Side.SERVER,
                        () ->
                                DebugEvent.of(
                                        DebugEvent.Side.SERVER,
                                        DebugEvent.Module.CORE,
                                        kind,
                                        DebugHub.job(scope),
                                        DebugEvent.safeResource(entry.fault().output()),
                                        outcome));
                if (!entry.active()) DebugHub.endIncident(entry.id());
                emitted++;
            }
        }
    }

    static void clear() {
        SCOPES.clear();
    }

    @Override
    void write(CompoundTag tag) {
        var id = profileId.save();
        if (id.length != 0) tag.putByteArray(PROFILE_ID, id);
        int i = 0;
        for (var entry : history.snapshot()) {
            tag.putByteArray(PREFIX + i++, JSON.toJson(entry).getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override
    void read(CompoundTag tag) {
        if (tag == null) return;
        if (tag.contains(PROFILE_ID)) profileId.restore(bytes(tag, PROFILE_ID));
        var saved = new ArrayList<IssueHistory.Entry>();
        for (int i = 0; i < IssueHistory.LIMIT && tag.contains(PREFIX + i); i++) {
            try {
                byte[] bytes = bytes(tag, PREFIX + i);
                if (bytes.length > 32768) continue;
                var entry =
                        JSON.fromJson(
                                new String(bytes, StandardCharsets.UTF_8),
                                IssueHistory.Entry.class);
                if (entry.id() != null
                        && entry.fault().reason() != null
                        && entry.detail().name() != null
                        && entry.detail().dimension() != null
                        && entry.detail().positions().size()
                                <= PacketLimits.MAX_HIGHLIGHT_POSITIONS) {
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
