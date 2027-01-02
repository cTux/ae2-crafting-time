package com.ctux.backport.time;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.core.Api;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobView;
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
    public final long seconds;
    public final Map<Item, Double> rates = new LinkedHashMap<>();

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
            grid = job.ctuxGrid();
            output = job.ctuxOutput();
            amount = job.ctuxAmount();
            elapsed = cpu.getElapsedTime();
            cpu.getListOfItem(rows, CraftingItemList.ACTIVE);
            cpu.getListOfItem(rows, CraftingItemList.PENDING);
        }
        if (grid == null || output == null || amount <= 0) return null;
        NetworkHistory data = NetworkHistory.of(grid);
        var timing =
                new Timing(
                        menu.containerId,
                        data.profiler.remainingSeconds(
                                NetworkHistory.key(grid, output), amount, elapsed));
        for (var row : rows) {
            data.recipes
                    .stats(NetworkHistory.key(grid, row))
                    .ifPresent(stats -> timing.rates.put(row.getItem(), stats.amountPerSecond()));
            if (timing.rates.size() >= LIMIT) break;
        }
        return timing;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(window);
        buf.writeLong(seconds);
        buf.writeVarInt(rates.size());
        rates.forEach(
                (item, rate) -> {
                    buf.writeVarInt(Registry.ITEM.getId(item));
                    buf.writeDouble(rate);
                });
    }

    public static Timing decode(FriendlyByteBuf buf) {
        Timing timing = new Timing(buf.readVarInt(), buf.readLong());
        int size = buf.readVarInt();
        if (size < 0 || size > LIMIT)
            throw new IllegalArgumentException("Invalid timing row count");
        for (int i = 0; i < size; i++) {
            var item = Registry.ITEM.byId(buf.readVarInt());
            double rate = buf.readDouble();
            if (!(rate > 0 && Double.isFinite(rate)))
                throw new IllegalArgumentException("Invalid crafting rate");
            timing.rates.put(item, rate);
        }
        return timing;
    }
}
