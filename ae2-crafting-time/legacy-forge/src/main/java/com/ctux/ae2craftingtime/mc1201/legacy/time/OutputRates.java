package com.ctux.ae2craftingtime.mc1201.legacy.time;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.guisync.PacketWritable;
import com.ctux.ae2craftingtime.mc1201.JobHistory;
import com.ctux.ae2craftingtime.mc1201.LegacyOutput;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;

public record OutputRates(Map<String, Double> rates) implements PacketWritable {
    public static final OutputRates INITIAL = new OutputRates(Map.of());
    private static final int LIMIT = 512;

    public static OutputRates collect(IGrid grid) {
        var rates = new HashMap<String, Double>();
        for (var key : grid.getCraftingService().getCraftables(k -> true)) {
            var id = LegacyOutput.id(key);
            if (id.length() > 256) continue;
            double rate = JobHistory.rate(grid, new GenericStack(key, key.getAmountPerUnit()));
            if (rate > 0) rates.put(id, rate);
            if (rates.size() == LIMIT) break;
        }
        return new OutputRates(Map.copyOf(rates));
    }

    public OutputRates(FriendlyByteBuf data) {
        this(
                data.<String, Double, HashMap<String, Double>>readMap(
                        FriendlyByteBuf.limitValue(HashMap::new, LIMIT),
                        buf -> buf.readUtf(256),
                        FriendlyByteBuf::readDouble));
    }

    @Override
    public void writeToPacket(FriendlyByteBuf data) {
        data.writeMap(rates, (buf, id) -> buf.writeUtf(id, 256), FriendlyByteBuf::writeDouble);
    }

    public long seconds(AEKey key, long amount) {
        var rate = rates.get(LegacyOutput.id(key));
        return rate == null ? -1 : (long) Math.ceil(amount / (rate * key.getAmountPerUnit()));
    }
}
