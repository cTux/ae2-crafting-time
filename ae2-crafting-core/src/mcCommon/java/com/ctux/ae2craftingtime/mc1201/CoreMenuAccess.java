package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.IntegrationRead;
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
    public interface Replacements {
        ICraftingCPU ae2craftingtime$replacement(IGrid grid);
        Object ae2craftingtime$profileScope(ICraftingCPU cpu);
    }

    public static Object profileScope(AbstractContainerMenu menu, Object cpu) {
        return menu instanceof Replacements replacements && cpu instanceof ICraftingCPU actual
                ? replacements.ae2craftingtime$profileScope(actual) : cpu;
    }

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

    static Object addonCpu(AbstractContainerMenu current, IGrid grid) {
        if (!(current instanceof CraftingCPUMenu menu)) return null;
        if (menu instanceof Replacements replacements) return replacements.ae2craftingtime$replacement(grid);
        var trinity = trinityCpu(menu);
        if (trinity != null) return trinity;
        // AdvancedAE uses its own menu slot even when its CPU implements ICraftingCPU.
        if (!ServerOptionsRuntime.enabled(com.ctux.ae2craftingtime.core.OptionFeature.ADVANCED_AE)) return null;
        try {
            return IntegrationRead.field(menu, CraftingCPUMenu.class, "advancedAE$advCpu", Object.class);
        } catch (IntegrationRead.Failure unavailable) {
            return null;
        }
    }

    public static ICraftingCPU trinityCpu(CraftingCPUMenu menu) {
        if (!ServerOptionsRuntime.enabled(com.ctux.ae2craftingtime.core.OptionFeature.DATA_ENERGISTICS_TRINITY)
                || !IntegrationLog.available("data_energistics")
                || IntegrationLog.disabled("data_energistics", "selected-cpu")) return null;
        try {
            var cpu = IntegrationRead.field(menu, CraftingCPUMenu.class, "dataEnergistics$cpu", Object.class);
            if (cpu instanceof ICraftingCPU worker && cpu.getClass().getName().equals(
                    "com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu")) {
                IntegrationLog.observe("data_energistics", "selected-cpu");
                return worker;
            }
            return null;
        } catch (IntegrationRead.Failure failure) {
            IntegrationLog.fail("data_energistics", "selected-cpu", failure.getMessage()
                    + ";retained=network_aggregates,cpu_profiling", false, failure.getCause());
            return null;
        }
    }
    private CoreMenuAccess() { }
}
