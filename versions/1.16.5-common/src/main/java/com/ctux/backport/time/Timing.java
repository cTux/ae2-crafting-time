package com.ctux.backport.time;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.me.common.MEMonitorableContainer;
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
import com.ctux.backport.time.mixin.TerminalAccess;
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

    String correlation;
    java.util.UUID selectedJob;
    Item blocked;
    private final Map<Item, Integer> chances = new LinkedHashMap<>();

    public int chance(Item item) {
        return chances.getOrDefault(item, 0);
    }

    public boolean noSpace;
    String reason;
    java.util.UUID incident;
    public final long seconds;
    TtcEstimate remaining;

    record Accuracy(float predicted, float actual) {}

    final Map<Item, Accuracy> accuracy = new LinkedHashMap<>();
    public final Map<Item, Double> rates = new LinkedHashMap<>();

    final java.util.Set<Item> waiting = new java.util.HashSet<>();
    final java.util.Set<Item> reliable = new java.util.HashSet<>();

    private Timing(int window, long seconds) {
        this.window = window;
        this.seconds = seconds;
    }

    private static final Map<MEMonitorableContainer<?>, Integer> sent =
            new java.util.WeakHashMap<>();

    private static Timing terminal(ServerPlayer player, MEMonitorableContainer<?> terminal) {
        if (!Settings.enabled(OptionFeature.PROFILING)
                || !terminal.stillValid(player)
                || !terminal.isPowered()
                || player.tickCount - sent.getOrDefault(terminal, -100) < 100) return null;
        var node = terminal.getNetworkNode();
        var monitor = ((TerminalAccess) terminal).ctuxMonitor();
        if (node == null || monitor == null) return null;
        var grid = node.getGrid();
        if (grid == null || !allowed(player, grid)) return null;
        sent.put(terminal, player.tickCount);
        var update = new Timing(terminal.containerId, -1);
        var history = NetworkHistory.of(grid);
        for (var stack : monitor.getStorageList()) {
            if (!(stack instanceof IAEItemStack item) || !item.isCraftable()) continue;
            history.recipes
                    .stats(NetworkHistory.key(grid, item))
                    .ifPresent(
                            stats -> {
                                update.rates.put(item.getItem(), stats.amountPerSecond());
                                if (stats.reliableEstimate()) update.reliable.add(item.getItem());
                            });
            if (update.rates.size() >= 512) break;
        }
        return update;
    }

    public boolean recurrent(int index) {
        return index >= 0 && recurrent.get(index);
    }

    private final java.util.BitSet recurrent = new java.util.BitSet();
    private final java.util.BitSet variants = new java.util.BitSet();

    public boolean variant(int index) {
        return index >= 0 && variants.get(index);
    }

    private void findVariants(
            appeng.container.me.crafting.CraftConfirmContainer menu,
            IGrid grid,
            ServerPlayer player) {
        var plan = menu.getPlan();
        if (plan == null || !plan.isSimulation()) return;
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        boolean canExtract = security.hasPermission(player, SecurityPermissions.EXTRACT);
        var job = ((PlanAccess) menu).ctuxJob();
        appeng.api.networking.storage.IStorageGrid storage =
                grid.getCache(appeng.api.networking.storage.IStorageGrid.class);
        var inventory =
                storage.getInventory(
                                Api.instance()
                                        .storage()
                                        .getStorageChannel(IItemStorageChannel.class))
                        .getStorageList();
        var entries = plan.getEntries();
        for (int i = 0; i < Math.min(LIMIT, entries.size()); i++) {
            var row = entries.get(i);
            if (row.getMissingAmount() <= 0) continue;
            var key = appeng.util.item.AEItemStack.fromItemStack(row.getItem());
            if (key == null) continue;
            if (Settings.enabled(OptionFeature.RECURRENT_DETECTION)
                    && job instanceof Recurrence loops
                    && loops.ctuxRecurrent(key)) recurrent.set(i);
            if (!canExtract) continue;
            var exact = inventory.findPrecise(key);
            if (exact != null && exact.getStackSize() > 0) continue;
            for (var other : inventory.findFuzzy(key, appeng.api.config.FuzzyMode.IGNORE_ALL)) {
                if (other.getStackSize() > 0
                        && other.getItem() == key.getItem()
                        && !other.equals(key)) {
                    variants.set(i);
                    break;
                }
            }
        }
    }

    public static Timing capture(ServerPlayer player) {
        var menu = player.containerMenu;
        if (menu instanceof MEMonitorableContainer<?> terminal) return terminal(player, terminal);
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
            if (cpu == null) return null;
            JobView job = (JobView) (Object) cpu;
            if (!cpu.isBusy()) {
                var network = job.ctuxGrid();
                if (network == null || !allowed(player, network)) return null;
                var idle = new Timing(menu.containerId, -1);
                idle.noSpace =
                        Settings.enabled(OptionFeature.NO_SPACE_DETECTION) && job.ctuxNoSpace();
                return idle;
            }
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
        if (menu instanceof appeng.container.me.crafting.CraftConfirmContainer plan)
            timing.findVariants(plan, grid, player);
        if (selected != null) {
            timing.selectedJob = selected.ctuxJobId();
            timing.correlation = com.ctux.ae2craftingtime.core.DebugHub.job(selected);
        }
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
            if (selected != null
                    && Settings.enabled(OptionFeature.CHANCE_OUTPUT_DETECTION)
                    && timing.chances.size() < LIMIT) {
                int odds = selected.ctuxChance(row);
                if (odds > 0 && odds < 10000) timing.chances.put(row.getItem(), odds);
            }
            if (selected != null
                    && Settings.enabled(OptionFeature.WAITING_TRACKING)
                    && selected.ctuxWaiting(row)
                    && timing.waiting.size() < LIMIT) timing.waiting.add(row.getItem());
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
        buf.writeBoolean(noSpace);
        buf.writeBoolean(correlation != null);
        if (correlation != null) buf.writeUtf(correlation, 32);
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
        buf.writeByteArray(recurrent.toByteArray());
        buf.writeByteArray(variants.toByteArray());
        buf.writeVarInt(chances.size());
        chances.forEach(
                (item, chance) -> {
                    buf.writeVarInt(Registry.ITEM.getId(item));
                    buf.writeVarInt(chance);
                });
        buf.writeVarInt(waiting.size());
        for (var item : waiting) buf.writeVarInt(Registry.ITEM.getId(item));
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
        timing.noSpace = buf.readBoolean();
        if (buf.readBoolean()) {
            String token = buf.readUtf(32);
            if (token.matches("[a-f0-9]{32}")) timing.correlation = token;
        }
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
        timing.recurrent.or(java.util.BitSet.valueOf(buf.readByteArray(LIMIT / 8)));
        timing.variants.or(java.util.BitSet.valueOf(buf.readByteArray(LIMIT / 8)));
        int probabilistic = buf.readVarInt();
        if (probabilistic < 0 || probabilistic > LIMIT)
            throw new IllegalArgumentException("Invalid chance count");
        for (int i = 0; i < probabilistic; i++) {
            var item = Registry.ITEM.byId(buf.readVarInt());
            int chance = buf.readVarInt();
            if (chance > 0 && chance < 10000) timing.chances.put(item, chance);
        }
        int pending = buf.readVarInt();
        if (pending < 0 || pending > LIMIT)
            throw new IllegalArgumentException("Invalid waiting row count");
        for (int i = 0; i < pending; i++) timing.waiting.add(Registry.ITEM.byId(buf.readVarInt()));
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
