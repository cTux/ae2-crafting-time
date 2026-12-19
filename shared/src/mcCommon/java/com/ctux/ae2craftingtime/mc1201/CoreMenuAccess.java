package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.ctux.ae2craftingtime.mc1201.mixin.CraftingCPUMenuAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** The native AE2 menu is the authority for one player's current grid and CPU. */
public final class CoreMenuAccess {
    public record Context(IGrid grid, ICraftingCPU cpu, int menuId) { }

    public static long cpuContext(AbstractContainerMenu menu) {
        var serial = menu instanceof CraftingStatusMenu status ? status.getSelectedCpuSerial() : -1;
        return ((long) menu.containerId << 32) | Integer.toUnsignedLong(serial);
    }

    public static Context current(ServerPlayer player) {
        if (player == null || player.level().getServer() == null || !player.level().getServer().isSameThread()
                || !(player.containerMenu instanceof AEBaseMenu menu) || !menu.stillValid(player)) return null;
        IGrid grid;
        ICraftingCPU cpu = null;
        if (menu instanceof CraftingCPUMenu craftingMenu) {
            var accessor = (CraftingCPUMenuAccessor) craftingMenu;
            grid = accessor.ae2craftingtime$getGrid();
            cpu = accessor.ae2craftingtime$getCpu();
        } else if (menu.getTarget() instanceof IActionHost host) {
            var node = host.getActionableNode();
            grid = node == null ? null : node.getGrid();
        } else return null;
        if (grid == null || grid.getPivot() == null || grid.getPivot().getLevel() != player.level()) return null;
        return new Context(grid, cpu, menu.containerId);
    }

    private CoreMenuAccess() { }
}
