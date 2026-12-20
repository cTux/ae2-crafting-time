package com.ctux.ae2craftingtime.mc1201;

import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.OptionFeature;
import net.minecraft.server.level.ServerPlayer;

/** Forge-only standard CPU operation after native menu, job and thread checks. */
public final class CoreSuspensionOperation {
    public static boolean request(ServerPlayer player, CraftingSuspension.Request request) {
        boolean accepted = decide(player, request);
        com.ctux.ae2craftingtime.core.DebugHub.emit(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                com.ctux.ae2craftingtime.core.DebugEvent.of(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                        com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                        com.ctux.ae2craftingtime.core.DebugEvent.Kind.SUSPENSION,
                        null,
                        "ae2craftingcore:suspension", accepted ?
                                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.ACCEPTED :
                                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.DENIED));
        return accepted;
    }

    private static boolean decide(ServerPlayer player, CraftingSuspension.Request request) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || request == null || !ServerOptionsRuntime.enabled(OptionFeature.CRAFTING_SUSPENSION)
                || !(player.containerMenu instanceof CraftingCPUMenu menu)) return false;
        var context = CoreMenuAccess.current(player);
        long cpuContext = CoreMenuAccess.cpuContext(menu);
        if (context == null || context.menuId() != request.containerId()
                || cpuContext != request.cpuContext()
                || context.cpu() == null || context.cpu().getClass() != CraftingCPUCluster.class
                || !standardCpuLogic(context.cpu(),
                        ((CraftingCPUCluster) context.cpu()).craftingLogic)
                || !context.grid().getCraftingService().getCpus().contains(context.cpu())) return false;
        var cpu = (CraftingCPUCluster) context.cpu();
        var logic = (CraftingSuspensionAccess) cpu.craftingLogic;
        return request.jobId().equals(logic.ae2craftingtime$jobId())
                && logic.ae2craftingtime$setSuspended(request.desired());
    }

    /** Exact native types are required; addon subclasses cannot enter this operation. */
    public static boolean standardCpuLogic(Object cpu, Object logic) {
        return cpu != null && cpu.getClass() == CraftingCPUCluster.class
                && logic != null && logic.getClass() == CraftingCpuLogic.class;
    }

    private CoreSuspensionOperation() { }
}
