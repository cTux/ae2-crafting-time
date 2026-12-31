package com.ctux.ae2craftingtime.testdriver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

final class ChannelBranch {
    private static final int PROVIDERS = 9;

    private ChannelBranch() {}

    static BlockPos select(ServerPlayer player, BlockPos cpu, IGrid grid) {
        int ready = 0;
        int starved = 0;
        for (int index = 0; index < PROVIDERS; index++) {
            var node = node(player, position(cpu, index));
            if (node == null
                    || node.getGrid() != grid
                    || !node.isPowered()
                    || !node.hasGridBooted()) continue;
            ready++;
            if (!node.meetsChannelRequirements()) starved |= 1 << index;
        }
        int index = starvedIndex(ready, starved);
        return index < 0 ? null : position(cpu, index);
    }

    static int starvedIndex(int ready, int starved) {
        return ready == PROVIDERS && Integer.bitCount(starved) == 1
                ? Integer.numberOfTrailingZeros(starved)
                : -1;
    }

    static String describe(ServerPlayer player, BlockPos cpu) {
        var states = new java.util.StringJoiner(",");
        for (int index = 0; index < PROVIDERS; index++) {
            var node = node(player, position(cpu, index));
            if (node == null) states.add("absent");
            else if (!node.isPowered()) states.add("unpowered");
            else if (!node.hasGridBooted()) states.add("booting");
            else states.add(node.meetsChannelRequirements() ? "ready" : "starved");
        }
        return states.toString();
    }

    private static BlockPos position(BlockPos cpu, int index) {
        return cpu.east(3 + index).north();
    }

    private static IGridNode node(ServerPlayer player, BlockPos position) {
        return player.level().getBlockEntity(position) instanceof IInWorldGridNodeHost host
                ? host.getGridNode(Direction.UP)
                : null;
    }
}
