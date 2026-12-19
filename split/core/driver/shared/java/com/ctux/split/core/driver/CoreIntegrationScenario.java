package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.blockentity.crafting.CraftingBlockEntity;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.AeKeyAmounts;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/** A focused addon job on the same disposable, historically loaded Core grid. */
final class CoreIntegrationScenario {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingcoredriver");
    private static final Map<String, Map<String, Set<String>>> CASES = Map.of(
            "1.20.1-forge", Map.of(
                    "m4-cpu", Set.of("native-control", "advancedae-cpu", "neoeco-cpu", "lightningtech-cpu", "megacells-cpu", "omnicells-cpu", "modern-ae2-additions-cpu"),
                    "m4-resource", Set.of("botanics-mana", "appflux-energy", "appmek-chemical", "ae2things-disk", "advancedperipherals-bridge", "mekanism-sawmill-chance"),
                    "m4-emc", Set.of("projectcell-emc", "appliede-emc"),
                    "m4-fork", Set.of("botanics-mana"),
                    "m4-expanded", Set.of("expandedae-cpu"),
                    "m4-provider", Set.of("extendedae-assembler", "extendedae-plus-mirror", "omnisequence-cpu", "crazyae2-provider", "bmaddon-assembler"),
                    "m4-pending", Set.of("neoeco-pending"),
                    "m4-batch", Set.of("neoeco-batch"),
                    "m4-external9", Set.of("neoeco-external"),
                    "m4-external10", Set.of("neoeco-external", "native-control")),
            "1.20.1-fabric", Map.of(
                    "m4-native", Set.of("megacells-cpu", "botanics-mana", "extendedae-assembler", "ae2things-disk")),
            "1.21.1-neoforge", Map.of(
                    "m4-cpu", Set.of("advancedae-cpu", "lightningtech-cpu", "megacells-cpu", "omnicells-cpu"),
                    "m4-resource", Set.of("appflux-energy", "appmek-chemical", "advancedperipherals-bridge"),
                    "m4-emc", Set.of("projectcell-emc", "appliede-emc"),
                    "m4-provider", Set.of("extendedae-assembler", "extendedae-plus-mirror", "bmaddon-assembler"),
                    "m4-data", Set.of("data-energistics-provider")),
            "26.1.2-neoforge", Map.of(
                    "m4-cpu", Set.of("advancedae-cpu", "omnicells-cpu", "lightningtech-provider"),
                    "m4-provider", Set.of("appflux-energy", "extendedae-assembler", "bmaddon-assembler")));
    private static String phase = "PREPARE";
    private static CoreAddonFixture fixture;
    private static Future<ICraftingPlan> plan;
    private static ICraftingCPU cpu;
    private static ProfileKey output;
    private static int before;
    private static int submittedAt;
    private static int calculationAttempts;
    private static int nextCalculationAt;
    private static int restoreGraphWaitStarted;
    private static java.util.UUID jobId;
    private static java.util.UUID companionId;
    private static int cancelledAt;

    private static final Set<String> RECOVERY_CASES = Set.of(
            "advancedae-cpu", "lightningtech-cpu", "neoeco-cpu", "neoeco-pending",
            "neoeco-batch", "neoeco-external");

    static boolean validCase(String graph, String caseId) {
        return graph != null && caseId != null && CASES.getOrDefault(CoreDriverTarget.ID, Map.of())
                .getOrDefault(graph, Set.of()).contains(caseId);
    }

    static boolean validStage(String caseId, String stage, String expectedJobId, Integer expectedSamples) {
        if (stage == null) return expectedJobId == null && expectedSamples == null;
        if (!RECOVERY_CASES.contains(caseId) || !Set.of("hold", "resume").contains(stage)) return false;
        if (stage.equals("hold")) return expectedJobId == null && expectedSamples == null;
        if (expectedSamples == null || expectedSamples < 0 || expectedJobId == null) return false;
        try { return java.util.UUID.fromString(expectedJobId).toString().equals(expectedJobId); }
        catch (IllegalArgumentException failure) { return false; }
    }

    static void reset() {
        phase = "PREPARE";
        fixture = null;
        plan = null;
        cpu = null;
        output = null;
        before = 0;
        submittedAt = 0;
        calculationAttempts = 0;
        nextCalculationAt = 0;
        restoreGraphWaitStarted = 0;
        jobId = null;
        companionId = null;
        cancelledAt = 0;
    }

    static boolean tick(MinecraftServer server, ServerPlayer player, IGrid grid, BlockPos terminal,
            String graph, String caseId, String stage, String expectedJobId, Integer expectedSamples) throws Exception {
        if (!validCase(graph, caseId)) throw new IllegalStateException("unreviewed Core addon case");
        if (!validStage(caseId, stage, expectedJobId, expectedSamples))
            throw new IllegalStateException("unreviewed Core recovery stage");
        if (fixture == null) requireSelectedAdapter(caseId);
        if (fixture == null) fixture = switch (caseId) {
            case "native-control" -> new CoreAddonFixture() {
                public boolean prepare(ServerPlayer viewer, IGrid nativeGrid, BlockPos pos) {
                    return nativeGrid.getCraftingService().isCraftable(output());
                }
                public ICraftingCPU cpu(ServerPlayer viewer, IGrid nativeGrid, BlockPos pos) {
                    var host = CoreDriverPlatform.level(viewer).getBlockEntity(pos.west(2));
                    return host instanceof CraftingBlockEntity storage ? storage.getCluster() : null;
                }
                public String owner() { return "ae2/native-control"; }
            };
            case "megacells-cpu" -> new CoreMegaCellsFixture();
            case "omnicells-cpu" -> new CoreMegaCellsFixture("ae2omnicells",
                    "ae2omnicells:omni_crafting_storage_1m_block",
                    "com.wintercogs.ae2omnicells.common.blocks.entities.OmniCraftingBlockEntity");
            case "modern-ae2-additions-cpu" -> new CoreExpandedAeFixture("mae2",
                    "mae2:4x_crafting_accelerator", 4);
            case "advancedae-cpu" -> targetFixture("CoreAdvancedAeFixture", null);
            case "lightningtech-cpu" -> targetFixture("CoreLightningCpuFixture", null);
            case "neoeco-cpu", "neoeco-pending", "neoeco-batch", "neoeco-external" ->
                    targetFixture("CoreNeoEcoFixture", caseId);
            case "lightningtech-provider" -> targetFixture("CoreLightningProviderFixture", null);
            case "data-energistics-provider" -> targetFixture("CoreDataEnergisticsFixture", null);
            case "extendedae-assembler" -> new CoreCraftingAssemblerFixture("extendedae",
                    "extendedae:ex_molecular_assembler");
            case "projectcell-emc" -> new CoreProjectCellFixture();
            case "appliede-emc" -> targetFixture("CoreAppliedEFixture", null);
            case "ae2things-disk" -> new CoreDiskFixture();
            case "omnisequence-cpu" -> targetFixture("CoreOmniSequenceFixture", null);
            case "crazyae2-provider" -> targetFixture("CoreCrazyProviderFixture", null);
            case "advancedperipherals-bridge" -> targetFixture("CoreAdvancedPeripheralsFixture", null);
            case "bmaddon-assembler" -> targetFixture("CoreBmAddonFixture", null);
            case "extendedae-plus-mirror" -> targetFixture("CoreExtendedPlusFixture", null);
            case "mekanism-sawmill-chance" -> targetFixture("CoreSawmillChanceFixture", null);
            case "expandedae-cpu" -> new CoreExpandedAeFixture();
            case "botanics-mana", "appflux-energy", "appmek-chemical" -> CoreResourceFixture.create(caseId);
            default -> throw new IllegalStateException("Core integration case has no server fixture: " + caseId);
        };
        if (phase.equals("PREPARE")) {
            if (server.getTickCount() < nextCalculationAt) return false;
            if (!fixture.prepare(player, grid, terminal)) return false;
            cpu = fixture.cpu(player, grid, terminal);
            if (cpu == null || (!"resume".equals(stage) && cpu.isBusy())) return false;
            if ("resume".equals(stage) && !cpu.isBusy())
                throw new IllegalStateException("saved addon CPU job did not resume as busy");
            fixture.verify(cpu);
            output = ProfilerBridge.key(ProfilerBridge.networkId(grid), fixture.output());
            before = ProfilerBridge.stats(output).map(stats -> stats.sampleCount()).orElse(0);
            if ("resume".equals(stage)) {
                if (before != expectedSamples)
                    throw new IllegalStateException("saved addon sample count changed: " + before);
                jobId = fixture.currentJobId(cpu);
                if (!jobId.toString().equals(expectedJobId) ||
                        !fixture.output().equals(cpu.getJobStatus().crafting().what()))
                    throw new IllegalStateException("saved addon job ID or output changed: " + jobId);
                if (!caseId.equals("neoeco-external")) {
                    var graphSnapshot = ProfilerBridge.activeJobGraph(cpu);
                    if (graphSnapshot.isEmpty()) {
                        if (restoreGraphWaitStarted == 0) restoreGraphWaitStarted = server.getTickCount();
                        if (server.getTickCount() - restoreGraphWaitStarted >= 100)
                            throw new IllegalStateException("saved addon estimate graph did not attach after grid recovery");
                        return false;
                    }
                    var graphState = graphSnapshot.get();
                    if (!output.equals(graphState.root()) ||
                            graphState.remainingAmounts().getOrDefault(output, 0L) <= 0)
                        throw new IllegalStateException("saved addon estimate graph lost its pending output");
                    LOG.info("CORE_DRIVER restored_graph case={} remaining={} edges={}", caseId,
                            graphState.remainingAmounts().get(output), graphState.dependencies().size());
                } else {
                    LOG.info("CORE_DRIVER external_bridge_restore case={} estimate=unsupported_no_serialization",
                            caseId);
                }
                submittedAt = server.getTickCount();
                phase = "CRAFTING";
                LOG.info("CORE_DRIVER integration_rejoined graph={} case={} job={} sample_count={}",
                        graph, caseId, jobId, before);
                return false;
            }
            if (!(CoreDriverPlatform.level(player).getBlockEntity(terminal.west(2))
                    instanceof CraftingBlockEntity host))
                throw new IllegalStateException("Core calculation machine disappeared");
            plan = grid.getCraftingService().beginCraftingCalculation(CoreDriverPlatform.level(player),
                    () -> IActionSource.ofMachine(host), fixture.output(), fixture.amount(),
                    CalculationStrategy.REPORT_MISSING_ITEMS);
            calculationAttempts++;
            phase = "CALCULATING";
            LOG.info("CORE_DRIVER integration_case={} owner={} cpu={} phase={}", caseId, fixture.owner(),
                    cpu.getClass().getName(), phase);
            return false;
        }
        if (phase.equals("CALCULATING")) {
            if (!plan.isDone()) return false;
            var calculated = plan.get();
            if (calculated.simulation()) {
                if (calculationAttempts < 3) {
                    nextCalculationAt = server.getTickCount() + 5;
                    phase = "PREPARE";
                    LOG.warn("CORE_DRIVER retry integration plan case={} attempt={} missing={} patterns={}",
                            caseId, calculationAttempts, calculated.missingItems(), calculated.patternTimes().size());
                    return false;
                }
                throw new IllegalStateException("addon job plan incomplete after retries: missing="
                        + calculated.missingItems() + " patterns=" + calculated.patternTimes().size());
            }
            jobId = fixture.submit(player, grid, cpu, calculated);
            // Virtual CPU providers allocate the active CPU at submission time.
            if (caseId.equals("advancedae-cpu")) {
                cpu = fixture.cpu(player, grid, terminal);
                if (cpu == null || !cpu.isBusy() || !jobId.equals(fixture.currentJobId(cpu)))
                    throw new IllegalStateException("AdvancedAE submission did not select its active job CPU");
            }
            LOG.info("CORE_DRIVER integration_submitted graph={} case={} owner={} job={} output={} amount={}",
                    graph, caseId, fixture.owner(), jobId, fixture.output().getId(), fixture.amount());
            submittedAt = server.getTickCount();
            phase = "hold".equals(stage) ? "HOLDING" : "CRAFTING";
            return false;
        }
        if (phase.equals("HOLDING")) {
            if (!externalPathReady(server, caseId, cpu)) return false;
            if (server.getTickCount() < submittedAt + 2 || !fixture.holdReady(cpu)) return false;
            if (!cpu.isBusy() || jobId == null || !jobId.equals(fixture.currentJobId(cpu)) ||
                    ProfilerBridge.stats(output).map(stats -> stats.sampleCount()).orElse(0) != before)
                throw new IllegalStateException("addon recovery hold did not preserve a pending native job");
            LOG.info("CORE_DRIVER INTEGRATION_HELD graph={} case={} job={} sample_count={} owner={} output={}",
                    graph, caseId, jobId, before, fixture.owner(), fixture.output().getId());
            phase = "DONE";
            return true;
        }
        if (phase.equals("CRAFTING")) {
            if (!("resume".equals(stage) && caseId.equals("neoeco-external")) &&
                    !externalPathReady(server, caseId, cpu)) return false;
            fixture.pump(player, grid, terminal);
            if ("resume".equals(stage)) {
                if (cpu.isBusy()) return false;
                var count = ProfilerBridge.stats(output).map(stats -> stats.sampleCount()).orElse(0);
                if (count != before)
                    throw new IllegalStateException("restored dispatched work created a timed sample: " + count);
                fixture.verify(cpu);
                fixture.finish(player, grid, terminal);
                LOG.info("CORE_DRIVER INTEGRATION_COMPLETED_RESTORED graph={} case={} job={} sample_delta=0 owner={}",
                        graph, caseId, jobId, fixture.owner());
                if (!(CoreDriverPlatform.level(player).getBlockEntity(terminal.west(2))
                        instanceof CraftingBlockEntity host))
                    throw new IllegalStateException("Core companion calculation machine disappeared");
                plan = grid.getCraftingService().beginCraftingCalculation(CoreDriverPlatform.level(player),
                        () -> IActionSource.ofMachine(host), fixture.output(), fixture.amount(),
                        CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = "CANCEL_CALCULATING";
                return false;
            }
            var current = ProfilerBridge.stats(output);
            if (current.isEmpty() || current.get().sampleCount() != before + 1) return false;
            var stats = current.get();
            long normalized = AeKeyAmounts.normalize(fixture.output(), fixture.amount());
            if (stats.unit() != AeKeyAmounts.unit(fixture.output()) || stats.sampleAmounts().isEmpty() ||
                    stats.sampleAmounts().get(stats.sampleAmounts().size() - 1) != normalized || cpu.isBusy())
                throw new IllegalStateException("addon job did not produce one normalized output");
            fixture.verify(cpu);
            fixture.finish(player, grid, terminal);
            LOG.info("CORE_DRIVER INTEGRATION_PASS graph={} case={} owner={} sample_delta=1 sample_count={} output={} unit={} elapsed_ticks={}",
                    graph, caseId, fixture.owner(), stats.sampleCount(), normalized, stats.unit(),
                    server.getTickCount() - submittedAt);
            phase = "DONE";
            return true;
        }
        if (phase.equals("CANCEL_CALCULATING")) {
            if (!plan.isDone()) return false;
            var calculated = plan.get();
            if (calculated.simulation())
                throw new IllegalStateException("recovered addon companion job is incomplete: " + calculated.missingItems());
            companionId = fixture.submit(player, grid, cpu, calculated);
            cpu = fixture.cpu(player, grid, terminal);
            if (companionId == null || companionId.equals(jobId) || cpu == null || !cpu.isBusy() ||
                    !companionId.equals(fixture.currentJobId(cpu)))
                throw new IllegalStateException("addon companion job did not acquire a distinct native link");
            if (caseId.equals("neoeco-external")) {
                submittedAt = server.getTickCount();
                phase = "COMPANION_BRIDGE_WAIT";
                return false;
            }
            CoreDriverPlatform.cancel(cpu);
            cancelledAt = server.getTickCount();
            phase = "CANCEL_WAIT";
            return false;
        }
        if (phase.equals("COMPANION_BRIDGE_WAIT")) {
            if (!externalPathReady(server, caseId, cpu)) return false;
            if (!cpu.isBusy() || !companionId.equals(fixture.currentJobId(cpu)))
                throw new IllegalStateException("NeoEco external companion stopped before bridge observation");
            CoreDriverPlatform.cancel(cpu);
            cancelledAt = server.getTickCount();
            phase = "CANCEL_WAIT";
            return false;
        }
        if (phase.equals("CANCEL_WAIT")) {
            if (cpu.isBusy() || server.getTickCount() < cancelledAt + 10) return false;
            var count = ProfilerBridge.stats(output).map(stats -> stats.sampleCount()).orElse(0);
            if (count != before)
                throw new IllegalStateException("companion cancellation altered recovered sample count: " + count);
            LOG.info("CORE_DRIVER INTEGRATION_RECOVERED graph={} case={} job={} cancelled_job={} sample_delta=0 sample_count={} owner={}",
                    graph, caseId, jobId, companionId, count, fixture.owner());
            phase = "DONE";
            return true;
        }
        return phase.equals("DONE");
    }

    private CoreIntegrationScenario() { }

    private static boolean externalPathReady(MinecraftServer server, String caseId, ICraftingCPU selected) {
        if (!caseId.equals("neoeco-external")) return true;
        if (CoreDriverPlatform.externalJobTracked(selected)) return true;
        if (server.getTickCount() < submittedAt + 20) return false;
        throw new IllegalStateException("NeoEco 20.5 external caller did not enter Core's tracked bridge");
    }

    private static void requireSelectedAdapter(String caseId) {
        String dependency = switch (caseId) {
            case "advancedae-cpu" -> "advanced_ae";
            case "lightningtech-cpu" -> "ae2lt";
            case "neoeco-cpu", "neoeco-pending", "neoeco-batch", "neoeco-external" -> "neoecoae";
            default -> null;
        };
        if (dependency == null) return;
        var decision = CoreIntegrationMixinPlugin.snapshot().get(dependency);
        String expected = switch (caseId) {
            case "advancedae-cpu" -> switch (CoreDriverTarget.ID) {
                case "1.20.1-forge" -> "advanced-cpu-1201";
                case "1.21.1-neoforge" -> "advanced-cpu-1211";
                default -> "advanced-cpu-26";
            };
            case "lightningtech-cpu" -> "time-wheel";
            case "neoeco-pending" -> "pending-accounting";
            case "neoeco-cpu", "neoeco-batch" -> "batched-long";
            case "neoeco-external" -> "external-bridge-20.5";
            default -> throw new IllegalStateException("unreviewed Core adapter case");
        };
        if (decision == null || !decision.reason().equals("selected") || !decision.variant().equals(expected))
            throw new IllegalStateException("Core addon adapter was not selected: dependency=" + dependency
                    + " expected=" + expected + " actual=" + decision);
        var missing = switch (dependency) {
            case "advanced_ae" -> "method:executeCrafting";
            case "ae2lt" -> "method:restoreJobFromNBT";
            case "neoecoae" -> caseId.equals("neoeco-external") ? "method:resolve" : "method:recordPushedPattern";
            default -> throw new IllegalStateException("unreviewed negative adapter family");
        };
        var projected = CoreMissingContractProjection.check(dependency, expected, missing,
                decision.installedVersion());
        var lostCapability = switch (dependency) {
            case "advanced_ae" -> "cpu-dispatch-and-output";
            case "ae2lt" -> "saved-job-recovery";
            case "neoecoae" -> caseId.equals("neoeco-external") ? "external-cpu-bridge" : "cpu-dispatch";
            default -> throw new IllegalStateException("unreviewed lost capability");
        };
        LOG.info("CORE_DRIVER INCOMPATIBLE_CONTRACT dependency={} installed_version={} variant={} removed={} reason={} lost_capability={} projection_only=true",
                dependency, decision.installedVersion(), expected, missing, projected.reason(), lostCapability);
    }

    private static CoreAddonFixture targetFixture(String simpleName, String argument) {
        try {
            var type = Class.forName("com.ctux.split.core.driver." + simpleName);
            return (CoreAddonFixture) (argument == null ? type.getDeclaredConstructor().newInstance() :
                    type.getDeclaredConstructor(String.class).newInstance(argument));
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new IllegalStateException("Target addon fixture is unavailable: " + simpleName, failure);
        }
    }
}
