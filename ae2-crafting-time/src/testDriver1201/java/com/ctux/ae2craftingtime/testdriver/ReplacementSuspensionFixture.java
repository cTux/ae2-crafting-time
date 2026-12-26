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
    private boolean checkedBusy;
    private boolean sawSoftCancel;
    private ICraftingPlan submittedPlan;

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
        submittedPlan = plan;
        var target = fixture.cpu(player, placement, grid);
        if (target == null) throw new IllegalStateException("No selectable " + type);
        if (scenario.equals("advancedae-cpu")) {
            var cluster = IntegrationRead.field(target, "cluster", Object.class);
            return IntegrationRead.invoke(cluster, "submitJob", ICraftingSubmitResult.class, grid, plan,
                    IActionSource.ofPlayer(player), null);
        }
        if (scenario.equals("lightningtech-cpu") && plan.finalOutput().amount() == 4) {
            // The four-item cancellation case needs a seed quota to enter native soft cancellation.
            try {
                var loop = Class.forName("com.moakiee.thunderbolt.core.crafting.plan.LoopCraftingPlan");
                var rule = Class.forName("com.moakiee.thunderbolt.core.crafting.loop.CraftingCpuRestrictedPattern");
                var host = IntegrationRead.field(target, "host", Object.class);
                var onlyThisHost = java.lang.reflect.Proxy.newProxyInstance(rule.getClassLoader(),
                        new Class<?>[]{rule}, (proxy, method, args) -> switch (method.getName()) {
                            case "acceptsCraftingCpu" -> args[0] == host;
                            case "equals" -> proxy == args[0];
                            case "hashCode" -> System.identityHashCode(proxy);
                            default -> "Suspension fixture time wheel";
                        });
                var raw = appeng.api.stacks.AEItemKey.of(net.minecraft.world.item.Items.RAW_IRON);
                plan = (ICraftingPlan) loop.getConstructor(appeng.crafting.CraftingPlan.class,
                        java.util.List.class, java.util.Map.class, java.util.Map.class, java.util.List.class)
                        .newInstance(plan, java.util.List.of(onlyThisHost), java.util.Map.of(raw, 1L),
                                java.util.Map.of(), java.util.List.of());
                return IntegrationRead.invoke(target, "submitJob", ICraftingSubmitResult.class, grid, plan,
                        IActionSource.ofPlayer(player), null);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot prepare Lightning Tech seed return", error);
            }
        }
        return grid.getCraftingService().submitJob(plan, null, target, false, IActionSource.ofPlayer(player));
    }

    void verifyBusyRejection(ServerPlayer player, IGrid grid) {
        if (checkedBusy) return;
        var logic = logic();
        var id = IntegrationRead.invoke(logic, "ae2craftingtime$jobId", java.util.UUID.class);
        var retry = IntegrationRead.invoke(logic, "trySubmitJob", ICraftingSubmitResult.class,
                grid, submittedPlan, IActionSource.ofPlayer(player), null);
        if (retry != appeng.crafting.execution.CraftingSubmitResult.CPU_BUSY
                || !id.equals(IntegrationRead.invoke(logic, "ae2craftingtime$jobId", java.util.UUID.class))
                || !IntegrationRead.invoke(logic, "ae2craftingtime$suspended", Boolean.class))
            throw new IllegalStateException("Busy submission disturbed the suspended job " + id);
        checkedBusy = true;
        System.out.println("AE2CT rejected busy submission engine=" + scenario + " job=" + id);
    }

    void observeCancel() {
        if (!scenario.equals("lightningtech-cpu") || sawSoftCancel) return;
        if (!busy()) throw new IllegalStateException("Lightning Tech skipped soft cancellation");
        if (IntegrationRead.invoke(logic(), "isSoftCancelling", Boolean.class)) {
            if (IntegrationRead.invoke(logic(), "isJobSuspended", Boolean.class))
                throw new IllegalStateException("Soft cancellation left player pause active");
            sawSoftCancel = true;
            System.out.println("AE2CT observed native Lightning Tech soft cancellation");
        }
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
        // The time wheel stays busy returning inventory after soft cancellation removes the job.
        boolean returningStock = sawSoftCancel && job == null;
        long waiting = busy && !returningStock ? IntegrationRead.invoke(logic, "getWaitingFor", Long.class, key) : 0;
        long remaining = busy && !returningStock ? IntegrationRead.field(job, "remainingAmount", Long.class) : 0;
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
