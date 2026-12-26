package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.networking.crafting.ICraftingLink;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;

/** Server-only fixture contract; every selected CPU must execute a real AE2 job. */
interface CoreAddonFixture {
    boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal);
    ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal);
    String owner();
    default void verify(ICraftingCPU cpu) { }
    default Object estimateScope(ICraftingCPU cpu) { return cpu; }
    default boolean jobBusy(ICraftingCPU cpu) { return cpu.isBusy(); }
    default void preJoinRestore(MinecraftServer server, BlockPos terminal, String expectedJobId) { }
    default void restoreRequester(ServerPlayer player, IGrid grid, ICraftingCPU cpu) { }
    default boolean holdReady(ICraftingCPU cpu) { return jobBusy(cpu); }
    default java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        var result = grid.getCraftingService().submitJob(plan, null, cpu, false, IActionSource.ofPlayer(player));
        if (!result.successful()) throw new IllegalStateException("addon job rejected: " + result);
        // AE2 returns a requester-side link only when a requester was supplied. The CPU-side
        // link exists for standalone jobs and is the one persisted with the executing job.
        return currentJobId(cpu);
    }
    default AEKey output() { return AEItemKey.of(Items.SMOOTH_STONE); }
    default long amount() { return 1L; }
    default void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        CoreDriverScenario.pumpOutput(player, grid, terminal.east(4).below());
    }
    default void finish(ServerPlayer player, IGrid grid, BlockPos terminal) { }
    /** The native link ID survives a stopped-world copy; no fixture-generated ID is used. */
    default java.util.UUID currentJobId(ICraftingCPU cpu) {
        try {
            Object logic;
            if (cpu instanceof appeng.me.cluster.implementations.CraftingCPUCluster cluster)
                logic = cluster.craftingLogic;
            else if (cpu.getClass().getName().startsWith("net.pedroksl.advanced_ae."))
                logic = cpu.getClass().getField("craftingLogic").get(cpu);
            else if (cpu.getClass().getName().equals(
                    "com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCpuPool")) {
                var active = (java.util.List<?>) cpu.getClass().getMethod("getActiveCpus").invoke(cpu);
                var busy = active.stream().filter(candidate -> ((ICraftingCPU) candidate).isBusy()).toList();
                if (busy.size() != 1) throw new IllegalStateException("Lightning Tech recovery has "
                        + busy.size() + " busy CPUs");
                logic = busy.get(0).getClass().getMethod("getCraftingLogic").invoke(busy.get(0));
            }
            else if (cpu.getClass().getName().startsWith("com.moakiee.ae2lt."))
                logic = cpu.getClass().getMethod("getCraftingLogic").invoke(cpu);
            else if (cpu.getClass().getName().startsWith("cn.dancingsnow.neoecoae."))
                logic = cpu.getClass().getMethod("getLogic").invoke(cpu);
            else throw new IllegalStateException("No native link reader for " + cpu.getClass().getName());
            var link = (ICraftingLink) logic.getClass().getMethod("getLastLink").invoke(logic);
            if (link == null) throw new IllegalStateException("Native CPU has no active job link");
            return link.getCraftingID();
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read native CPU job link", failure);
        }
    }
}
