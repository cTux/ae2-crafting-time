package com.ctux.split.debug.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;
import com.ctux.monitor.MonitorEntity;
import com.ctux.monitor.MonitorHost;
import com.ctux.monitor.MonitorMenu;
import com.ctux.monitor.MonitorMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;

/** Uses Monitor's real block, grid, menu and private highlight route. */
final class DebugDriverOptionalMonitor {
    record Result(boolean page, boolean highlight) { }
    private static boolean placed;
    private static boolean clicked;
    private static long openedAt;

    static void reset() { placed = false; clicked = false; openedAt = 0; }

    static Result tick(ServerPlayer player, IGrid grid, BlockPos terminal, boolean allowClick) {
        if (player == null || grid == null || terminal == null) return new Result(false, false);
        var level = (net.minecraft.server.level.ServerLevel) player.level();
        var monitorPos = terminal.south(2);
        if (!placed) {
            if (!level.isEmptyBlock(monitorPos) || !level.isEmptyBlock(terminal.south()))
                throw new IllegalStateException("Debug Monitor fixture footprint is occupied");
            var block = (BlockItem) MonitorMod.item("ae2issuesmonitor:monitor");
            level.setBlockAndUpdate(monitorPos, block.getBlock().defaultBlockState());
            PartHelper.setPart(level, terminal.south(), null, player,
                    AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
            placed = true;
            return new Result(false, false);
        }
        if (!(level.getBlockEntity(monitorPos) instanceof MonitorEntity monitor) || !monitor.node.isReady())
            return new Result(false, false);
        if (monitor.node.getGrid() != grid) {
            var host = (IInWorldGridNodeHost) level.getBlockEntity(terminal);
            var anchor = java.util.Arrays.stream(Direction.values()).map(host::getGridNode)
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (anchor == null || monitor.node.getNode() == null) return new Result(false, false);
            GridHelper.createConnection(anchor, monitor.node.getNode());
            return new Result(false, false);
        }
        if (!(player.containerMenu instanceof MonitorMenu menu)) {
            MonitorHost.open(player, monitorPos);
            openedAt = level.getGameTime();
            return new Result(false, false);
        }
        net.minecraft.world.inventory.AbstractContainerMenu vanillaMenu = menu;
        vanillaMenu.broadcastChanges();
        if (menu.data.get(2) != com.ctux.ae2craftingtime.core.IssueHistory.Filter.ACTIVE.ordinal()) {
            if (!vanillaMenu.clickMenuButton(player, 101))
                throw new IllegalStateException("Active native incident filter was denied");
            return new Result(true, false);
        }
        if (level.getGameTime() - openedAt < 30) return new Result(true, false);
        if (!allowClick) return new Result(true, false);
        if (clicked) return new Result(true, false);
        int rows = menu.data.get(3);
        for (int row = 0; row < rows; row++) {
            int base = 4 + row * MonitorMenu.STRIDE;
            if ((menu.data.get(base + 3) & 3) != 3) continue;
            int item = (menu.data.get(base) & 65535) | (menu.data.get(base + 1) << 16);
            if (item != net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(
                    net.minecraft.world.item.Items.SMOOTH_STONE)) continue;
            if (!vanillaMenu.clickMenuButton(player, row)) continue;
            clicked = true;
            return new Result(true, player.containerMenu != menu && menu.data.get(MonitorMenu.UNAVAILABLE) == 0);
        }
        return new Result(true, false);
    }

    private DebugDriverOptionalMonitor() { }
}
