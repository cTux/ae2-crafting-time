package com.ctux.backport.time;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.core.Api;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.CraftingSuspension.Request;
import com.ctux.ae2craftingtime.core.CraftingSuspension.Snapshot;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobPrediction;
import com.ctux.backport.core.JobView;
import com.ctux.backport.core.Settings;
import com.ctux.backport.time.mixin.PlanAccess;
import com.ctux.backport.time.mixin.StatusAccess;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

public final class Timing {
    public static final int LIMIT = 1024;
    public final int window;
    Snapshot state;

    static boolean allowed(ServerPlayer player, IGrid grid) {
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        return security.hasPermission(player, SecurityPermissions.CRAFT);
    }

    private static long context(int window, JobView job) {
        return ((long) window << 32) | (job.ctuxJobId().hashCode() & 0xffffffffL);
    }

    public static void apply(ServerPlayer player, Request request) {
        if (!Settings.enabled(OptionFeature.CRAFTING_SUSPENSION)
                || player == null
                || request == null) return;
        var menu = player.containerMenu;
        if (!(menu instanceof StatusAccess status)
                || request.containerId() != menu.containerId
                || !menu.stillValid(player)
                || player.isSpectator()) return;
        var cpu = status.ctuxCpu();
        if (cpu == null || !cpu.isBusy()) return;
        JobView job = (JobView) (Object) cpu;
        if (!request.jobId().equals(job.ctuxJobId())
                || request.cpuContext() != context(menu.containerId, job)) return;
        IGrid grid = job.ctuxGrid();
        if (grid != null && allowed(player, grid)) job.ctuxSuspend(request.desired());
    }

    static Request request(FriendlyByteBuf buf) {
        if (buf.readableBytes() != CraftingSuspension.LENGTH) return null;
        byte[] raw = new byte[CraftingSuspension.LENGTH];
        buf.readBytes(raw);
        try {
            return CraftingSuspension.decodeRequest(raw);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    java.util.UUID selectedJob;
    Item blocked;
    String reason;
    java.util.UUID incident;
    public final long seconds;
    TtcEstimate remaining;

    record Accuracy(float predicted, float actual) {}

    final Map<Item, Accuracy> accuracy = new LinkedHashMap<>();
    public final Map<Item, Double> rates = new LinkedHashMap<>();

    final java.util.Set<Item> reliable = new java.util.HashSet<>();

    private Timing(int window, long seconds) {
        this.window = window;
        this.seconds = seconds;
    }

    public static Timing capture(ServerPlayer player) {
        var menu = player.containerMenu;
        if (!(menu instanceof PlanAccess || menu instanceof StatusAccess)) return null;
        IGrid grid;
        IAEItemStack output;
        long amount;
        long elapsed;
        JobView selected = null;
        var rows =
                Api.instance().storage().getStorageChannel(IItemStorageChannel.class).createList();
        if (menu instanceof PlanAccess plan) {
            var job = plan.ctuxJob();
            if (job == null || job.getOutput() == null) return null;
            grid = plan.ctuxGrid();
            output = job.getOutput();
            amount = output.getStackSize();
            elapsed = 0;
            job.populatePlan(rows);
        } else {
            var cpu = ((StatusAccess) menu).ctuxCpu();
            if (cpu == null || !cpu.isBusy()) return null;
            JobView job = (JobView) (Object) cpu;
            selected = job;
            grid = job.ctuxGrid();
            output = job.ctuxOutput();
            amount = job.ctuxAmount();
            elapsed = cpu.getElapsedTime();
            cpu.getListOfItem(rows, CraftingItemList.ACTIVE);
            cpu.getListOfItem(rows, CraftingItemList.PENDING);
        }
        if (grid == null || output == null || amount <= 0 || !allowed(player, grid)) return null;
        NetworkHistory data = NetworkHistory.of(grid);
        var timing =
                new Timing(
                        menu.containerId,
                        data.profiler.remainingSeconds(
                                NetworkHistory.key(grid, output), amount, elapsed));
        if (selected != null) timing.selectedJob = selected.ctuxJobId();
        if (selected != null)
            timing.remaining =
                    JobPrediction.remaining(selected.ctuxPrediction(), data).orElse(null);
        if (Settings.enabled(OptionFeature.CRAFTING_SUSPENSION)
                && selected != null
                && allowed(player, grid)
                && !player.isSpectator()) {
            timing.state =
                    new Snapshot(
                            menu.containerId,
                            context(menu.containerId, selected),
                            selected.ctuxJobId(),
                            true,
                            true,
                            selected.ctuxSuspended());
            if (selected.ctuxSuspended()) return timing;
        }
        var active = selected == null ? null : data.incidents.active(selected);
        if (active != null) {
            timing.blocked =
                    Registry.ITEM.get(
                            new net.minecraft.resources.ResourceLocation(active.fault().output()));
            timing.reason = active.fault().reason();
            timing.incident = active.id();
        }
        for (var row : rows) {
            data.recipes
                    .stats(NetworkHistory.key(grid, row))
                    .ifPresent(
                            stats -> {
                                timing.rates.put(row.getItem(), stats.amountPerSecond());
                                if (stats.reliableEstimate()) timing.reliable.add(row.getItem());
                                data.accuracy
                                        .stats(NetworkHistory.key(grid, row))
                                        .ifPresent(
                                                a ->
                                                        timing.accuracy.put(
                                                                row.getItem(),
                                                                new Accuracy(
                                                                        (float)
                                                                                a
                                                                                        .lastPredictedSeconds(),
                                                                        (float)
                                                                                a
                                                                                        .lastActualWallSeconds())));
                            });
            if (timing.rates.size() >= LIMIT) break;
        }
        return timing;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(window);
        buf.writeLong(seconds);
        buf.writeBoolean(selectedJob != null);
        if (selectedJob != null) buf.writeUUID(selectedJob);
        buf.writeBoolean(remaining != null);
        if (remaining != null) {
            buf.writeDouble(remaining.durationMs());
            buf.writeBoolean(remaining.reliable());
        }
        buf.writeBoolean(state != null);
        if (state != null) buf.writeBytes(CraftingSuspension.encode(state));
        buf.writeBoolean(incident != null);
        if (incident != null) {
            buf.writeUUID(incident);
            buf.writeVarInt(Registry.ITEM.getId(blocked));
            buf.writeUtf(reason, 32);
        }
        buf.writeVarInt(rates.size());
        rates.forEach(
                (item, rate) -> {
                    buf.writeVarInt(Registry.ITEM.getId(item));
                    buf.writeDouble(rate);
                    buf.writeBoolean(reliable.contains(item));
                    Accuracy sample = accuracy.get(item);
                    buf.writeBoolean(sample != null);
                    if (sample != null) {
                        buf.writeFloat(sample.predicted());
                        buf.writeFloat(sample.actual());
                    }
                });
    }

    public static Timing decode(FriendlyByteBuf buf) {
        Timing timing = new Timing(buf.readVarInt(), buf.readLong());
        if (buf.readBoolean()) timing.selectedJob = buf.readUUID();
        if (buf.readBoolean())
            timing.remaining = new TtcEstimate(buf.readDouble(), buf.readBoolean());
        if (buf.readBoolean()) {
            byte[] raw = new byte[CraftingSuspension.LENGTH];
            buf.readBytes(raw);
            timing.state = CraftingSuspension.decodeSnapshot(raw);
        }
        if (buf.readBoolean()) {
            timing.incident = buf.readUUID();
            timing.blocked = Registry.ITEM.byId(buf.readVarInt());
            timing.reason = buf.readUtf(32);
        }
        int size = buf.readVarInt();
        if (size < 0 || size > LIMIT)
            throw new IllegalArgumentException("Invalid timing row count");
        for (int i = 0; i < size; i++) {
            var item = Registry.ITEM.byId(buf.readVarInt());
            double rate = buf.readDouble();
            if (!(rate > 0 && Double.isFinite(rate)))
                throw new IllegalArgumentException("Invalid crafting rate");
            timing.rates.put(item, rate);
            if (buf.readBoolean()) timing.reliable.add(item);
            if (buf.readBoolean()) {
                var sample = new Accuracy(buf.readFloat(), buf.readFloat());
                if (!(sample.predicted() > 0
                        && Float.isFinite(sample.predicted())
                        && sample.actual() >= 0
                        && Float.isFinite(sample.actual())))
                    throw new IllegalArgumentException("Invalid accuracy measurement");
                timing.accuracy.put(item, sample);
            }
        }
        return timing;
    }
}
