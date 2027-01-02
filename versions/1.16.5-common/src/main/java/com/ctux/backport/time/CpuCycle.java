package com.ctux.backport.time;

import appeng.api.networking.crafting.ICraftingGrid;
import appeng.container.me.crafting.CraftingStatusContainer;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobPrediction;
import com.ctux.backport.core.JobView;
import com.ctux.backport.time.mixin.StatusAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** AE2 8 has a cycling selector. Keep its selection and data sync on the server. */
public record CpuCycle(int window, UUID expected, boolean descending, boolean backwards) {
    private static final Map<ServerPlayer, Integer> last = new WeakHashMap<>();

    private record Choice(UUID id, double millis) {}

    CpuCycle(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readUUID(), buf.readBoolean(), buf.readBoolean());
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(window);
        buf.writeUUID(expected);
        buf.writeBoolean(descending);
        buf.writeBoolean(backwards);
    }

    public void apply(ServerPlayer player) {
        if (player == null
                || player.isSpectator()
                || !(player.containerMenu instanceof CraftingStatusContainer menu)
                || menu.containerId != window
                || !menu.stillValid(player)
                || player.tickCount - last.getOrDefault(player, -5) < 3) return;
        StatusAccess access = (StatusAccess) menu;
        JobView selected = (JobView) (Object) access.ctuxCpu();
        if (selected == null || !expected.equals(selected.ctuxJobId())) return;
        var grid = selected.ctuxGrid();
        if (grid == null || !Timing.allowed(player, grid)) return;
        last.put(player, player.tickCount);
        ICraftingGrid crafting = grid.getCache(ICraftingGrid.class);
        var choices = new ArrayList<Choice>();
        var history = NetworkHistory.of(grid);
        for (var cpu : crafting.getCpus()) {
            if (!cpu.isBusy()) continue;
            if (!(cpu instanceof JobView view) || choices.size() >= 256) {
                menu.cycleSelectedCPU(!backwards);
                return;
            }
            double millis =
                    view.ctuxSuspended()
                            ? Double.NaN
                            : JobPrediction.remaining(view.ctuxPrediction(), history)
                                    .map(e -> e.durationMs())
                                    .orElse(Double.NaN);
            choices.add(new Choice(view.ctuxJobId(), descending ? -millis : millis));
        }
        choices.sort(Comparator.comparingDouble(Choice::millis).thenComparing(Choice::id));
        for (int index = 0; index < choices.size(); index++) {
            if (!expected.equals(choices.get(index).id())) continue;
            var next =
                    choices.get(Math.floorMod(index + (backwards ? -1 : 1), choices.size())).id();
            for (int step = 0; step < choices.size(); step++) {
                if (next.equals(selected.ctuxJobId())) break;
                menu.cycleSelectedCPU(!backwards);
                selected = (JobView) (Object) access.ctuxCpu();
                if (selected == null) break;
            }
            break;
        }
    }
}
