package com.ctux.split.core.driver;

import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEParts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** Builds a saved, inspectable AE cable connection for a remote addon CPU. */
final class CoreDriverCables {
    static boolean hasOpenSide(ServerPlayer player, BlockPos pos, IInWorldGridNodeHost host) {
        var level = CoreDriverPlatform.level(player);
        for (var side : Direction.values())
            if (host.getGridNode(side) != null && passable(level, pos.relative(side))) return true;
        return false;
    }

    static void connect(ServerPlayer player, BlockPos terminal, BlockPos target, IInWorldGridNodeHost host) {
        var level = CoreDriverPlatform.level(player);
        var start = terminal.east(5).north();
        var goals = new HashSet<BlockPos>();
        for (var side : Direction.values()) {
            var neighbor = target.relative(side);
            if (host.getGridNode(side) != null && passable(level, neighbor)) goals.add(neighbor);
        }
        if (goals.isEmpty() || !passable(level, start))
            throw new IllegalStateException("No open AE cable endpoint for addon CPU at " + target);
        int minX = Math.min(start.getX(), target.getX()) - 6;
        int maxX = Math.max(start.getX(), target.getX()) + 6;
        int minY = Math.min(start.getY(), target.getY()) - 4;
        int maxY = Math.max(start.getY(), target.getY()) + 6;
        int minZ = Math.min(start.getZ(), target.getZ()) - 6;
        int maxZ = Math.max(start.getZ(), target.getZ()) + 6;
        var queue = new ArrayDeque<BlockPos>();
        var previous = new HashMap<BlockPos, BlockPos>();
        queue.add(start);
        previous.put(start, start);
        BlockPos end = null;
        while (!queue.isEmpty() && previous.size() < 30000) {
            var current = queue.removeFirst();
            if (goals.contains(current)) { end = current; break; }
            for (var side : Direction.values()) {
                var next = current.relative(side);
                if (next.getX() < minX || next.getX() > maxX || next.getY() < minY || next.getY() > maxY ||
                        next.getZ() < minZ || next.getZ() > maxZ || previous.containsKey(next) ||
                        !passable(level, next)) continue;
                previous.put(next, current);
                queue.addLast(next);
            }
        }
        if (end == null) throw new IllegalStateException("No open AE cable route to addon CPU at " + target);
        var path = new ArrayList<BlockPos>();
        for (var pos = end; !pos.equals(start); pos = previous.get(pos)) path.add(pos);
        path.add(start);
        var cable = AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT);
        for (int i = path.size() - 1; i >= 0; i--) {
            var pos = path.get(i);
            if (level.getBlockEntity(pos) instanceof CableBusBlockEntity) continue;
            PartHelper.setPart(level, pos, null, player, cable);
            if (!(level.getBlockEntity(pos) instanceof CableBusBlockEntity))
                throw new IllegalStateException("AE cable placement failed at " + pos);
        }
    }

    private static boolean passable(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos) || level.getBlockEntity(pos) instanceof CableBusBlockEntity;
    }

    private CoreDriverCables() { }
}
