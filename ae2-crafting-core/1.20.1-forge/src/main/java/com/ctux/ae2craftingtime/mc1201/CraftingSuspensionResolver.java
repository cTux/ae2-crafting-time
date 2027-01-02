package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.me.crafting.CraftingCPUMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.ctux.ae2craftingtime.core.IntegrationRead;
import com.ctux.ae2craftingtime.integration.ForgeSuspensionSelection;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Resolve on the server for each broadcast and again for each action. */
public final class CraftingSuspensionResolver {
    public static CraftingSuspensionAccess current(ServerPlayer player) {
        if (!(player.containerMenu instanceof CraftingCPUMenu menu)) return null;
        var context = CoreMenuAccess.current(player);
        if (context == null) return null;
        if (context.cpu() == null) {
            var selected = replacement(menu, context.grid());
            return selected == null ? null : logic(selected);
        }
        if (!(context.cpu() instanceof CraftingCPUCluster cpu)
                || !CoreSuspensionOperation.standardCpuLogic(cpu, cpu.craftingLogic)
                || !context.grid().getCraftingService().getCpus().contains(cpu)) return null;
        return (CraftingSuspensionAccess) cpu.craftingLogic;
    }

    public static ICraftingCPU replacement(CraftingCPUMenu menu, IGrid grid) {
        if (grid == null) return null;
        ICraftingCPU selected = null;
        try {
            for (var adapter : ForgeSuspensionSelection.active()) {
                var cpu =
                        IntegrationRead.field(
                                menu, CraftingCPUMenu.class, adapter.slot(), ICraftingCPU.class);
                if (cpu == null) continue;
                if (selected != null
                        || !cpu.getClass().getName().equals(adapter.cpu())
                        || IntegrationRead.invoke(cpu, "getGrid", IGrid.class) != grid
                        || !grid.getCraftingService().getCpus().contains(cpu)
                        || logic(cpu) == null) return null;
                if (menu instanceof CraftingStatusMenu status) {
                    var serials =
                            IntegrationRead.field(
                                    status, CraftingStatusMenu.class, "cpuSerialMap", Map.class);
                    var listed =
                            IntegrationRead.field(
                                    status, CraftingStatusMenu.class, "lastCpuSet", Set.class);
                    if (serials == null
                            || listed == null
                            || !listed.contains(cpu)
                            || !Integer.valueOf(status.getSelectedCpuSerial())
                                    .equals(serials.get(cpu))) return null;
                }
                selected = cpu;
            }
        } catch (IntegrationRead.Failure unavailable) {
            return null;
        }
        return selected;
    }

    public static CraftingSuspensionAccess logic(ICraftingCPU cpu) {
        for (var adapter : ForgeSuspensionSelection.active()) {
            if (!cpu.getClass().getName().equals(adapter.cpu())) continue;
            var value = IntegrationRead.field(cpu, adapter.field(), Object.class);
            if (value instanceof CraftingSuspensionAccess logic
                    && value.getClass().getName().equals(adapter.logic())
                    && IntegrationRead.field(value, "cpu", Object.class) == cpu) return logic;
        }
        return null;
    }

    private CraftingSuspensionResolver() {}
}
