package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.PacketLimits;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Bounded, private Monitor highlight payload. No incident ID or client-supplied grid crosses the wire. */
public record MonitorHighlightPacket(String networkId, String dimensionId,
        String outputId, List<BlockPos> positions) {
    public MonitorHighlightPacket {
        if (networkId == null || networkId.length() > 128 || dimensionId == null ||
                dimensionId.length() > 128 || positions == null || positions.isEmpty() ||
                positions.size() > PacketLimits.MAX_HIGHLIGHT_POSITIONS)
            throw new IllegalArgumentException("Invalid Monitor highlight scope");
        PacketLimits.checkedOutputId(outputId);
        positions = List.copyOf(positions);
    }

    public static void write(MonitorHighlightPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.networkId, 128);
        buffer.writeUtf(packet.dimensionId, 128);
        buffer.writeUtf(packet.outputId, 256);
        buffer.writeVarInt(packet.positions.size());
        packet.positions.forEach(buffer::writeBlockPos);
    }

    public static MonitorHighlightPacket read(FriendlyByteBuf buffer) {
        String network = buffer.readUtf(128);
        String dimension = buffer.readUtf(128);
        String output = buffer.readUtf(256);
        int size = buffer.readVarInt();
        if (size < 1 || size > PacketLimits.MAX_HIGHLIGHT_POSITIONS)
            throw new IllegalArgumentException("Invalid Monitor highlight count");
        var positions = new ArrayList<BlockPos>(size);
        for (int i = 0; i < size; i++) positions.add(buffer.readBlockPos());
        return new MonitorHighlightPacket(network, dimension, output, positions);
    }
}
