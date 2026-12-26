package com.ctux.ae2craftingtime.testdriver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.IntegrationRead;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Use the existing physical addon structures on the two-provider iron grid. */
final class ReplacementSuspensionFixture {
    private final String type;
    private final String scenario;
    private AddonCpuFixture<Object> fixture;
    private Object placement;
    private ICraftingCPU worker;
    private boolean ready;
    private boolean checkedNative;
    private boolean checkedDisabled;

    static String requested() { return System.getenv("AE2CT_SUSPENSION_FIXTURE"); }

    ReplacementSuspensionFixture(String scenario) {
        this.scenario = scenario;
        type = switch (scenario) {
            case "advancedae-cpu" -> "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU";
            case "neoeco-cpu" -> "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU";
            case "lightningtech-cpu" -> "com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCPU";
            default -> throw new IllegalArgumentException("Unsupported suspension engine " + scenario);
        };
    }

    @SuppressWarnings("unchecked")
    boolean prepare(ServerPlayer player, BlockPos terminal, IGrid grid) {
        if (ready) return fixture.cpu(player, placement, grid) != null;
        if (fixture == null) {
            fixture = (AddonCpuFixture<Object>) AddonCpuFixture.create(scenario);
            placement = fixture.place(player, new FixtureMarker(1, "craft-plan", "ae2-crafting-time",
                    "disposable", new FixtureMarker.Position(terminal.getX(), terminal.getY(), terminal.getZ(),
                    "NORTH"), "minecraft:iron_ingot"));
            return false;
        }
        ready = fixture.finish(player, placement);
        // A formed controller may only register its worker on the next grid update.
        return false;
    }

    ICraftingSubmitResult submit(ServerPlayer player, IGrid grid, ICraftingPlan plan) {
        worker = null;
        var target = fixture.cpu(player, placement, grid);
        if (target == null) throw new IllegalStateException("No selectable " + type);
        if (scenario.equals("advancedae-cpu")) {
            var cluster = IntegrationRead.field(target, "cluster", Object.class);
            return IntegrationRead.invoke(cluster, "submitJob", ICraftingSubmitResult.class, grid, plan,
                    IActionSource.ofPlayer(player), null);
        }
        return grid.getCraftingService().submitJob(plan, null, target, false, IActionSource.ofPlayer(player));
    }

    boolean bind(IGrid grid) {
        var matches = grid.getCraftingService().getCpus().stream()
                .filter(cpu -> cpu.getClass().getName().equals(type) && cpu.isBusy()).toList();
        if (matches.isEmpty()) return false;
        if (matches.size() != 1) throw new IllegalStateException("Ambiguous replacement CPU");
        worker = matches.get(0);
        System.out.println("AE2CT suspension engine=" + scenario + " worker=" + type
                + " logic=" + logic().getClass().getName() + " job="
                + IntegrationRead.invoke(logic(), "ae2craftingtime$jobId", java.util.UUID.class));
        return true;
    }

    void checkNativeAction(boolean enabled) {
        if (scenario.equals("advancedae-cpu") || (enabled ? checkedNative : checkedDisabled)) return;
        var logic = logic();
        boolean eco = scenario.equals("neoeco-cpu");
        var flag = eco ? "JobUserPaused" : "JobSuspended";
        if (!busy()) throw new IllegalStateException("No active native job");
        if (enabled) {
            boolean internal = eco && IntegrationRead.invoke(logic, "isJobSuspended", Boolean.class);
            if (eco) IntegrationRead.invoke(logic, "setJobSuspended", Void.class, true);
            try {
                IntegrationRead.invoke(logic, "set" + flag, Void.class, false);
                if (ProfilerBridge.isSuspended(scope()) || IntegrationRead.invoke(logic, "is" + flag, Boolean.class))
                    throw new IllegalStateException("Native Resume left player pause active");
                if (eco && !IntegrationRead.invoke(logic, "isJobSuspended", Boolean.class))
                    throw new IllegalStateException("Native Resume cleared ECO engine suspension");
                IntegrationRead.invoke(logic, "set" + flag, Void.class, true);
                if (!ProfilerBridge.isSuspended(scope()) || !IntegrationRead.invoke(logic, "is" + flag, Boolean.class))
                    throw new IllegalStateException("Native Pause was not reflected in the profiler");
            } finally {
                if (eco) IntegrationRead.invoke(logic, "setJobSuspended", Void.class, internal);
            }
            checkedNative = true;
        } else {
            IntegrationRead.invoke(logic, "set" + flag, Void.class, true);
            if (IntegrationRead.invoke(logic, "is" + flag, Boolean.class))
                throw new IllegalStateException("Native Pause bypassed disabled world setting");
            checkedDisabled = true;
        }
        System.out.println("AE2CT native suspension verified engine=" + scenario + " enabled=" + enabled);
    }

    private Object logic() {
        return IntegrationRead.field(worker, scenario.equals("neoeco-cpu") ? "logic" : "craftingLogic", Object.class);
    }

    Object scope() { return scenario.equals("advancedae-cpu") ? worker : logic(); }
    boolean busy() { return worker != null && worker.isBusy(); }

    StandardCraftFixture.SuspensionState state(AEKey key, long output, long raw, int input, int produced) {
        var logic = logic();
        boolean busy = worker.isBusy();
        var job = IntegrationRead.field(logic, "job", Object.class);
        var id = IntegrationRead.invoke(logic, "ae2craftingtime$jobId", java.util.UUID.class);
        boolean paused = IntegrationRead.invoke(logic, "ae2craftingtime$suspended", Boolean.class);
        long waiting = busy ? IntegrationRead.invoke(logic, "getWaitingFor", Long.class, key) : 0;
        long remaining = busy ? IntegrationRead.field(job, "remainingAmount", Long.class) : 0;
        // ECO 20.4.2 accepts machine output before delivering it to storage on its next tick.
        if (busy && scenario.equals("neoeco-cpu") && "20.4.2".equals(System.getenv("AE2CT_SUSPENSION_VERSION"))) {
            var buffered = IntegrationRead.field(job, "bufferedFinalOutput", Object.class);
            waiting += IntegrationRead.field(buffered, "amount", Long.class);
        }
        return new StandardCraftFixture.SuspensionState(busy ? id.toString() : "", busy, paused,
                ProfilerBridge.isSuspended(scope()), remaining - waiting, waiting, remaining, output, raw,
                input, produced);
    }
}
