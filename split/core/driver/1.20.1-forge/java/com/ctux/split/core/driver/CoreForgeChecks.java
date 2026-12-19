package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.ctux.ae2craftingtime.api.ExternalCpuProfiling;
import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.mc1201.CoreMenuAccess;
import com.ctux.ae2craftingtime.mc1201.CoreSuspensionOperation;
import com.ctux.ae2craftingtime.mc1201.CraftingSuspensionAccess;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ServerPlayer;

/** Forge-only Core operation and legacy bridge compatibility checks. */
public final class CoreForgeChecks {
    public static void check(ServerPlayer player, IGrid grid, ICraftingCPU selected) throws Exception {
        var cpu = (CraftingCPUCluster) selected;
        var logic = (CraftingSuspensionAccess) cpu.craftingLogic;
        var context = CoreMenuAccess.current(player);
        if (context == null || context.cpu() != cpu || context.grid() != grid || logic.ae2craftingtime$jobId() == null)
            throw new IllegalStateException("Forge suspension lacks current native job/menu");
        var wrongJob = new CraftingSuspension.Request(context.menuId(),
                CoreMenuAccess.cpuContext(player.containerMenu), UUID.randomUUID(), true);
        if (CoreSuspensionOperation.request(player, wrongJob))
            throw new IllegalStateException("Forge accepted stale suspension job");
        var current = new CraftingSuspension.Request(context.menuId(),
                CoreMenuAccess.cpuContext(player.containerMenu), logic.ae2craftingtime$jobId(), true);
        if (!CoreSuspensionOperation.request(player, current) || !logic.ae2craftingtime$suspended())
            throw new IllegalStateException("Forge authorized suspension failed");
        var resume = new CraftingSuspension.Request(context.menuId(),
                CoreMenuAccess.cpuContext(player.containerMenu), logic.ae2craftingtime$jobId(), false);
        if (!CoreSuspensionOperation.request(player, resume) || logic.ae2craftingtime$suspended())
            throw new IllegalStateException("Forge authorized resume failed");
        if (CompletableFuture.supplyAsync(() -> CoreSuspensionOperation.request(player, current))
                .get(5, TimeUnit.SECONDS)) throw new IllegalStateException("Forge accepted off-thread suspension");
        var bridge = ExternalCpuProfiling.class;
        bridge.getDeclaredMethod("startJob", ICraftingCPU.class, IGrid.class, ICraftingPlan.class,
                IActionSource.class, long.class);
        bridge.getDeclaredMethod("expectOutput", ICraftingCPU.class, IGrid.class, AEKey.class,
                long.class, long.class);
        bridge.getDeclaredMethod("acceptOutput", ICraftingCPU.class, IGrid.class, AEKey.class,
                long.class, long.class);
        bridge.getDeclaredMethod("finishJob", ICraftingCPU.class, boolean.class, long.class);
        bridge.getDeclaredMethod("setSuspended", ICraftingCPU.class, boolean.class, long.class);
        bridge.getDeclaredMethod("remainingMillis", ICraftingCPU.class);
        if (CompletableFuture.supplyAsync(() -> ExternalCpuProfiling.remainingMillis(cpu).isPresent())
                .get(5, TimeUnit.SECONDS)) throw new IllegalStateException("Forge legacy bridge escaped server thread");
    }

    private CoreForgeChecks() { }
}
