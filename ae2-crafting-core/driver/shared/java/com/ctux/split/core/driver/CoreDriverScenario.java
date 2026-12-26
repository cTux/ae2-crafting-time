package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.GridHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;
import appeng.me.cluster.implementations.CraftingCPUCalculator;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.ae2craftingtime.mc1201.CoreReadApi;
import com.ctux.ae2craftingtime.mc1201.CoreLocateOperation;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.google.gson.Gson;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Drives one native craft against a marked disposable Core-only AE2 grid. */
public final class CoreDriverScenario {
    private record Marker(String sourceFixtureId, String disposableWorldId, int x, int y, int z,
            String outputId, Integer expectedSamples, Integer expectedResolvedIncidents, String mode,
            Long historicalDiamondAmount, Long historicalDiamondDurationTicks,
            String integrationGraph, String integrationCase, String integrationStage,
            String expectedJobId, Integer expectedAddonSamples,
            String settingsCase, String settingsStage) { }

    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingcoredriver");
    private static MinecraftServer active;
    private static Marker marker;
    private static Future<ICraftingPlan> plan;
    private static ICraftingCPU cpu;
    private static IGrid grid;
    private static ProfileKey key;
    private static ServerPlayer player;
    private static int before;
    private static int deadline;
    private static int cancelledAt;
    private static int submittedAt;
    private static int gridReadyAt;
    private static int nextCalculationAt;
    private static int calculationAttempts;
    private static int cancelCalculationAttempts;
    private static boolean stocked;
    private static boolean forgeChecked;
    private static int timeProbeUntil;
    private static int debugHoldUntil;
    private static boolean debugIncident;
    private static boolean debugRecoveryAllowed;
    private static appeng.api.networking.IGridConnection providerConnection;
    private static com.ctux.ae2craftingtime.core.IssueHistory oldHistory;
    private static String oldNetworkId;
    private static java.util.Set<java.util.UUID> oldIncidentIds = java.util.Set.of();
    private static String phase = "INIT";

    public static void tick(MinecraftServer server) {
        if (active != server) {
            active = server;
            marker = null;
            plan = null;
            cpu = null;
            grid = null;
            key = null;
            player = null;
            before = 0;
            deadline = 0;
            gridReadyAt = 0;
            nextCalculationAt = 0;
            calculationAttempts = 0;
            cancelCalculationAttempts = 0;
            stocked = false;
            forgeChecked = false;
            timeProbeUntil = 0;
            debugHoldUntil = 0;
            debugIncident = false;
            debugRecoveryAllowed = false;
            providerConnection = null;
            oldHistory = null;
            oldNetworkId = null;
            CoreIntegrationScenario.reset();
            phase = "INIT";
        }
            if (phase.equals("DONE") || phase.equals("FAILED")) return;
        try {
            if (phase.equals("INIT")) {
                var path = server.getWorldPath(LevelResource.ROOT).resolve(".ae2-crafting-core-fixture.json");
                if (!Files.isRegularFile(path)) return;
                marker = new Gson().fromJson(Files.readString(path), Marker.class);
                if (marker == null || !"ae2-crafting-core".equals(marker.sourceFixtureId())
                        || marker.disposableWorldId() == null || marker.disposableWorldId().isBlank()
                        || !"minecraft:smooth_stone".equals(marker.outputId()))
                    throw new IllegalStateException("invalid Core disposable fixture marker");
                if ("settings".equals(marker.mode())) {
                    if (!CoreSettingsDriverScenario.valid(marker.settingsCase(), marker.settingsStage()))
                        throw new IllegalStateException("invalid Core settings case/stage marker");
                    phase = "SETTINGS";
                    LOG.info("CORE_SETTINGS SERVER_READY case={} stage={} marker={}",
                            marker.settingsCase(), marker.settingsStage(), marker.disposableWorldId());
                    return;
                }
                if ("integration".equals(marker.mode()) &&
                        !CoreIntegrationScenario.validCase(marker.integrationGraph(), marker.integrationCase()))
                    throw new IllegalStateException("Core integration case does not belong to the sealed graph");
                if ("integration".equals(marker.mode()) &&
                        !CoreIntegrationScenario.validStage(marker.integrationCase(), marker.integrationStage(),
                                marker.expectedJobId(), marker.expectedAddonSamples()))
                    throw new IllegalStateException("Core integration recovery marker is invalid");
                if (!"profiling-disabled".equals(marker.mode())
                        && (marker.historicalDiamondAmount() != null || marker.historicalDiamondDurationTicks() != null)) {
                    var diamond = ProfilerBridge.stats(AEItemKey.of(Items.DIAMOND)).orElseThrow(
                            () -> new IllegalStateException("transplanted diamond history was not loaded"));
                    if (diamond.unit() != com.ctux.ae2craftingtime.core.ProfileUnit.ITEM
                            || diamond.sampleCount() != 1
                            || !diamond.sampleAmounts().contains(marker.historicalDiamondAmount())
                            || !diamond.sampleDurationTicks().contains(marker.historicalDiamondDurationTicks()))
                        throw new IllegalStateException("transplanted diamond history differs from M1 baseline");
                    LOG.info("CORE_DRIVER transplanted_diamond amount={} duration_ticks={} unit=ITEM",
                            marker.historicalDiamondAmount(), marker.historicalDiamondDurationTicks());
                }
                phase = "BUILD_GRID";
                LOG.info("CORE_DRIVER marker={} phase={}", marker.disposableWorldId(), phase);
            }
            if (deadline != 0 && !phase.equals("DONE") && server.getTickCount() >= deadline)
                throw new IllegalStateException("native craft timed out in " + phase);
            if (phase.equals("SETTINGS")) {
                if (CoreSettingsDriverScenario.tick(server, marker.settingsCase(), marker.settingsStage()))
                    phase = "DONE";
                return;
            }
            if ("integration".equals(marker.mode()) && "resume".equals(marker.integrationStage()))
                CoreIntegrationScenario.preJoinRestore(server,
                        new BlockPos(marker.x(), marker.y(), marker.z()),
                        marker.integrationCase(), marker.expectedJobId());
            if (phase.equals("BUILD_GRID")) {
                player = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                if (player == null) return;
                if (deadline == 0) deadline = server.getTickCount() + 2400;
                var level = CoreDriverPlatform.level(player);
                var terminal = new BlockPos(marker.x(), marker.y(), marker.z());
                if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost)) {
                    var positions = java.util.List.of(terminal, terminal.west(1), terminal.west(2),
                            terminal.east(1), terminal.east(2), terminal.east(3), terminal.east(4),
                            terminal.below(), terminal.east(4).below(), terminal.east(5));
                    if (positions.stream().anyMatch(pos -> !level.isEmptyBlock(pos)))
                        throw new IllegalStateException("Core fixture area is not empty");
                    var cable = AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT);
                    for (var pos : java.util.List.of(terminal, terminal.west(1), terminal.east(1), terminal.east(3)))
                        PartHelper.setPart(level, pos, null, player, cable);
                    CoreDriverPlatform.place(player, terminal.west(2), "16k_crafting_storage");
                    CoreDriverPlatform.place(player, terminal.east(2), "drive");
                    CoreDriverPlatform.place(player, terminal.below(), "creative_energy_cell");
                    CoreDriverPlatform.place(player, terminal.east(4), "pattern_provider");
                    CoreDriverPlatform.place(player, terminal.east(5), "controller");
                    level.setBlockAndUpdate(terminal.east(4).below(), Blocks.FURNACE.defaultBlockState());
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -3; dz <= -1; dz++) {
                        var floor = terminal.offset(dx, -1, dz);
                        if (level.isEmptyBlock(floor))
                            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                    }
                }
                player.connection.teleport(terminal.getX() + 0.5, terminal.getY(), terminal.getZ() - 2.5,
                        0f, 0f);
                phase = "CONNECT_GRID";
            }
            if (phase.equals("CONNECT_GRID")) {
                var level = CoreDriverPlatform.level(player);
                var terminal = new BlockPos(marker.x(), marker.y(), marker.z());
                if (!(level.getBlockEntity(terminal.west(2)) instanceof CraftingBlockEntity storage)
                        || !(level.getBlockEntity(terminal.east(2)) instanceof DriveBlockEntity drive)
                        || !(level.getBlockEntity(terminal.east(4)) instanceof PatternProviderBlockEntity provider))
                    return;
                if (!storage.getMainNode().isReady()) return;
                if (!storage.isFormed()) {
                    var calculator = new CraftingCPUCalculator(storage);
                    calculator.updateBlockEntities(calculator.createCluster(level, terminal.west(2), terminal.west(2)),
                            level, terminal.west(2), terminal.west(2));
                }
                var anchor = node(level, terminal);
                if (anchor == null) return;
                for (var pos : java.util.List.of(terminal.west(2), terminal.east(2), terminal.below(),
                        terminal.east(4))) {
                    var other = node(level, pos);
                    if (other == null) return;
                    if (other.getGrid() != anchor.getGrid()) {
                        var connection = GridHelper.createConnection(anchor, other);
                        if (pos.equals(terminal.east(4))) providerConnection = connection;
                    }
                }
                if (anchor.getGrid() == null || storage.getCluster() == null || !storage.getCluster().isActive()) return;
                if (!stocked) {
                    if (!CoreDriverPlatform.stock(drive, anchor.getGrid())) return;
                    stocked = true;
                }
                CoreDriverPlatform.pattern(provider);
                gridReadyAt = server.getTickCount();
                phase = "WAIT_GRID";
                LOG.info("CORE_DRIVER fixture grid-ready terminal={}", terminal);
            }
            if (phase.equals("WAIT_GRID")) {
                if (server.getTickCount() < gridReadyAt + 3 || server.getTickCount() < nextCalculationAt) return;
                player = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                if (player == null) return;
                var level = CoreDriverPlatform.level(player);
                var pos = new BlockPos(marker.x(), marker.y(), marker.z());
                if (!(level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host)) return;
                grid = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                        .map(node -> node.getGrid()).filter(Objects::nonNull).findFirst().orElse(null);
                var driveNode = node(level, pos.east(2));
                var providerNode = node(level, pos.east(4));
                var integration = "integration".equals(marker.mode());
                // Native submissions consume stock. A held job can likewise restore with less
                // than the initial 64 items, so only require the seed before a fresh submit.
                var requireStock = !integration || (!"resume".equals(marker.integrationStage())
                        && CoreIntegrationScenario.requiresBaselineStock());
                if (grid == null || driveNode == null || providerNode == null
                        || (!integration && !grid.getCraftingService().isCraftable(AEItemKey.of(Items.SMOOTH_STONE)))
                        || (requireStock && grid.getStorageService().getInventory().getAvailableStacks()
                                .get(AEItemKey.of(Items.STONE)) < 64)
                        || (requireStock && grid.getStorageService().getCachedInventory()
                                .get(AEItemKey.of(Items.STONE)) < 64)
                        || (!integration && grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.SMOOTH_STONE)).isEmpty())
                        || !driveNode.isActive() ||
                        (!"extendedae-plus-mirror".equals(marker.integrationCase()) && !providerNode.isActive())) return;
                if (integration) {
                    if (CoreIntegrationScenario.tick(server, player, grid, pos, marker.integrationGraph(),
                            marker.integrationCase(), marker.integrationStage(), marker.expectedJobId(),
                            marker.expectedAddonSamples())) phase = "DONE";
                    return;
                }
                cpu = grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                        .findFirst().orElse(null);
                if (cpu == null) return;
                key = ProfilerBridge.key(ProfilerBridge.networkId(grid), AEItemKey.of(Items.SMOOTH_STONE));
                before = ProfilerBridge.stats(key).map(value -> value.sampleCount()).orElse(0);
                var mode = marker.mode() == null ? "native" : marker.mode();
                if (!java.util.Set.of("native", "profiling-disabled", "history-disabled", "debug").contains(mode))
                    throw new IllegalStateException("unknown Core fixture mode: " + mode);
                if (mode.equals("profiling-disabled") == ServerOptionsRuntime.enabled(OptionFeature.PROFILING)
                        || mode.equals("history-disabled") == ServerOptionsRuntime.enabled(OptionFeature.SAVE_HISTORY))
                    throw new IllegalStateException("Core fixture settings do not match " + mode);
                player.closeContainer();
                if (CoreReadApi.stats(player, grid, AEItemKey.of(Items.SMOOTH_STONE)).isPresent()
                        || CoreReadApi.remaining(player, grid, cpu).isPresent()
                        || !CoreReadApi.incidents(player, grid, Integer.MAX_VALUE).isEmpty())
                    throw new IllegalStateException("unauthorized Core read returned server data");
                var resolved = IssueService.history(grid).snapshot().stream()
                        .filter(entry -> !entry.active() && entry.fault().output().equals(key.outputId())).count();
                if (!mode.equals("profiling-disabled") && marker.expectedSamples() != null && before != marker.expectedSamples())
                    throw new IllegalStateException("historical sample count changed: " + before);
                if (marker.expectedResolvedIncidents() != null
                        && resolved < marker.expectedResolvedIncidents())
                    throw new IllegalStateException("resolved incident history was not restored: " + resolved);
                LOG.info("CORE_DRIVER restored samples={} resolved_incidents={}", before, resolved);
                var craftingHost = (CraftingBlockEntity) level.getBlockEntity(pos.west(2));
                plan = grid.getCraftingService().beginCraftingCalculation(level,
                        () -> IActionSource.ofMachine(craftingHost), AEItemKey.of(Items.SMOOTH_STONE), 1,
                        CalculationStrategy.REPORT_MISSING_ITEMS);
                calculationAttempts++;
                phase = "CALCULATING";
                LOG.info("CORE_DRIVER phase={} attempt={} before={} network={} cached_stone={} patterns={}",
                        phase, calculationAttempts, before, key.networkId(),
                        grid.getStorageService().getCachedInventory().get(AEItemKey.of(Items.STONE)),
                        grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.SMOOTH_STONE)).size());
            }
            if (phase.equals("CALCULATING") && plan.isDone()) {
                var calculated = plan.get();
                if (calculated.simulation()) {
                    if (calculationAttempts < 3) {
                        nextCalculationAt = server.getTickCount() + 5;
                        phase = "WAIT_GRID";
                        LOG.warn("CORE_DRIVER retry native plan attempt={} {}", calculationAttempts,
                                planDiagnostics(calculated));
                        return;
                    }
                    throw new IllegalStateException("native plan incomplete: " + planDiagnostics(calculated));
                }
                var result = grid.getCraftingService().submitJob(calculated, null, cpu, false,
                        IActionSource.ofPlayer(player));
                if (!result.successful()) throw new IllegalStateException("native job rejected: " + result);
                submittedAt = server.getTickCount();
                phase = "CRAFTING";
                LOG.info("CORE_DRIVER phase={}", phase);
            }
            if (phase.equals("CRAFTING")) {
                pumpOutput(player, grid, new BlockPos(marker.x() + 4, marker.y() - 1, marker.z()));
                if ("profiling-disabled".equals(marker.mode())) {
                    if (server.getTickCount() >= submittedAt + 20 && !cpu.isBusy()) {
                        var count = ProfilerBridge.stats(key).map(value -> value.sampleCount()).orElse(0);
                        if (count != before) throw new IllegalStateException("disabled collection added a sample");
                        phase = "DONE";
                        LOG.info("CORE_DRIVER PASS collection_disabled sample_count={}", count);
                    }
                    return;
                }
                var stats = ProfilerBridge.stats(key);
                if (stats.isPresent() && stats.get().sampleCount() == before + 1) {
                    var amounts = stats.get().sampleAmounts();
                    if (amounts.isEmpty() || amounts.get(amounts.size() - 1) != 1L)
                        throw new IllegalStateException("wrong normalized native sample amount");
                    phase = "WAIT_CANCEL";
                    LOG.info("CORE_DRIVER native_sample count={} unit={} amount=1",
                            stats.get().sampleCount(), stats.get().unit());
                    var menuHost = CoreDriverPlatform.level(player).getBlockEntity(
                            new BlockPos(marker.x() - 2, marker.y(), marker.z()));
                    if (!(menuHost instanceof CraftingBlockEntity craftingHost))
                        throw new IllegalStateException("native CPU menu host disappeared");
                    MenuOpener.open(CraftingCPUMenu.TYPE, player, MenuLocators.forBlockEntity(craftingHost));
                    var authorized = CoreReadApi.stats(player, grid, AEItemKey.of(Items.SMOOTH_STONE));
                    if (authorized.isEmpty() || authorized.get().sampleCount() != before + 1
                            || CoreReadApi.incidents(player, grid, 0).size() > 10)
                        throw new IllegalStateException("authorized Core read is missing or unbounded");
                    if (CoreReadApi.remaining(player, grid, cpu).isPresent())
                        throw new IllegalStateException("idle CPU reported a known remaining estimate");
                    player.closeContainer();
                    if (CoreReadApi.stats(player, grid, AEItemKey.of(Items.SMOOTH_STONE)).isPresent())
                        throw new IllegalStateException("closed Core menu retained read authorization");
                    LOG.info("CORE_DRIVER authorized_read bounded=true stale_rejected=true unknown_empty=true");
                    if ("history-disabled".equals(marker.mode())) {
                        phase = "DONE";
                        LOG.info("CORE_DRIVER PASS history_disabled in_memory_sample=true");
                    }
                }
            }
            if (phase.equals("WAIT_CANCEL") && !cpu.isBusy() && server.getTickCount() >= nextCalculationAt) {
                before = ProfilerBridge.stats(key).orElseThrow().sampleCount();
                var craftingHost = (CraftingBlockEntity) CoreDriverPlatform.level(player).getBlockEntity(
                        new BlockPos(marker.x() - 2, marker.y(), marker.z()));
                plan = grid.getCraftingService().beginCraftingCalculation(CoreDriverPlatform.level(player),
                        () -> IActionSource.ofMachine(craftingHost), AEItemKey.of(Items.SMOOTH_STONE),
                        "debug".equals(marker.mode()) ? 1 : 64,
                        CalculationStrategy.REPORT_MISSING_ITEMS);
                cancelCalculationAttempts++;
                phase = "CALCULATING_CANCEL";
            }
            if (phase.equals("CALCULATING_CANCEL") && plan.isDone()) {
                var calculated = plan.get();
                if (calculated.simulation()) {
                    if (cancelCalculationAttempts < 3) {
                        nextCalculationAt = server.getTickCount() + 5;
                        phase = "WAIT_CANCEL";
                        LOG.warn("CORE_DRIVER retry cancel plan attempt={} {}", cancelCalculationAttempts,
                                planDiagnostics(calculated));
                        return;
                    }
                    throw new IllegalStateException("cancel plan incomplete: " + planDiagnostics(calculated));
                }
                var result = grid.getCraftingService().submitJob(calculated, null, cpu, false,
                        IActionSource.ofPlayer(player));
                if (!result.successful()) throw new IllegalStateException("cancel job rejected: " + result);
                phase = "debug".equals(marker.mode()) ? "DEBUG_STALL" : "WAIT_INCIDENT";
            }
            if (phase.equals("DEBUG_STALL") && IssueService.history(grid).snapshot().stream()
                    .anyMatch(entry -> entry.active() && entry.fault().output().equals(key.outputId()))) {
                debugIncident = true;
                debugHoldUntil = server.getTickCount() + 900;
                phase = "DEBUG_HOLD";
                LOG.info("CORE_DRIVER debug same_job_stalled=true hold_deadline={}", debugHoldUntil);
            }
            if (phase.equals("DEBUG_HOLD")) {
                if (server.getTickCount() >= debugHoldUntil)
                    throw new IllegalStateException("Debug held job was not acknowledged before deadline");
                if (debugRecoveryAllowed) phase = "DEBUG_RECOVER";
            }
            if (phase.equals("DEBUG_RECOVER")) {
                pumpOutput(player, grid, new BlockPos(marker.x() + 4, marker.y() - 1, marker.z()));
                var stats = ProfilerBridge.stats(key);
                if (!cpu.isBusy() && stats.isPresent() && stats.get().sampleCount() == before + 1) {
                    if (IssueService.history(grid).snapshot().stream().anyMatch(entry -> entry.active()
                            && entry.fault().output().equals(key.outputId())))
                        throw new IllegalStateException("Recovered Debug job left an active incident");
                    phase = "DONE";
                    LOG.info("CORE_DRIVER PASS debug_same_job_stall_recover_complete=true sample_count={}",
                            stats.get().sampleCount());
                }
            }
            if (phase.equals("WAIT_INCIDENT") && IssueService.history(grid).snapshot().stream()
                    .anyMatch(entry -> entry.active() && entry.fault().output().equals(key.outputId()))) {
                if (Boolean.getBoolean("ae2ct.timeDriverProbe")) {
                    if (timeProbeUntil == 0) {
                        timeProbeUntil = server.getTickCount() + 1000;
                        LOG.info("CORE_DRIVER time_warning_hold until_tick={}", timeProbeUntil);
                    }
                    if (server.getTickCount() < timeProbeUntil) return;
                }
                var cpuHost = CoreDriverPlatform.level(player).getBlockEntity(
                        new BlockPos(marker.x() - 2, marker.y(), marker.z()));
                if (!(cpuHost instanceof CraftingBlockEntity craftingHost))
                    throw new IllegalStateException("active CPU menu host disappeared");
                MenuOpener.open(CraftingCPUMenu.TYPE, player, MenuLocators.forBlockEntity(craftingHost));
                var incidents = CoreReadApi.incidents(player, grid, 0);
                if (incidents.isEmpty() || incidents.size() > 10 || incidents.stream().noneMatch(
                        entry -> entry.active() && entry.outputId().equals(key.outputId())))
                    throw new IllegalStateException("authorized incident view lost the active incident");
                try {
                    incidents.clear();
                    throw new IllegalStateException("incident view is mutable");
                } catch (UnsupportedOperationException expected) { }
                var activeEstimate = CoreReadApi.remaining(player, grid, cpu);
                if (activeEstimate.isPresent() && activeEstimate.get().durationMs() <= 0)
                    throw new IllegalStateException("active Core estimate is not positive");
                var located = CoreLocateOperation.locate(player, key.outputId());
                if (located == null || located.positions().isEmpty()
                        || !located.networkId().equals(ProfilerBridge.networkId(grid)))
                    throw new IllegalStateException("authorized Core provider lookup failed");
                LOG.info("CORE_DRIVER authorized_incident_read count={} immutable=true active_estimate_present={}",
                        incidents.size(), activeEstimate.isPresent());
                if (!forgeChecked) {
                    try {
                        Class.forName("com.ctux.split.core.driver.CoreForgeChecks")
                                .getMethod("check", ServerPlayer.class, IGrid.class, ICraftingCPU.class)
                                .invoke(null, player, grid, cpu);
                        LOG.info("CORE_DRIVER forge_suspension authorized=true stale_rejected=true "
                                + "context_rejected=true container_rejected=true disabled_rejected=true "
                                + "custom_types_rejected=true off_thread_rejected=true bridge_signatures=true");
                    } catch (ClassNotFoundException absentOnOtherLoaders) {
                        // This driver source is shared by Fabric and NeoForge.
                    }
                    forgeChecked = true;
                    player.closeContainer();
                    return;
                }
                player.closeContainer();
                if (CoreLocateOperation.locate(player, key.outputId()) != null)
                    throw new IllegalStateException("closed menu retained Core locate authority");
                oldHistory = IssueService.history(grid);
                oldIncidentIds = oldHistory.snapshot().stream().filter(entry -> entry.active()
                        && entry.fault().output().equals(key.outputId())).map(entry -> entry.id())
                        .collect(java.util.stream.Collectors.toUnmodifiableSet());
                oldNetworkId = ProfilerBridge.networkId(grid);
                LOG.info("CORE_DRIVER incident active network={} output={}", oldNetworkId, key.outputId());
                var terminal = new BlockPos(marker.x(), marker.y(), marker.z());
                if (providerConnection != null) providerConnection.destroy();
                CoreDriverPlatform.level(player).setBlockAndUpdate(terminal.east(3), Blocks.AIR.defaultBlockState());
                phase = "TOPO_SPLIT";
            }
            if (phase.equals("TOPO_SPLIT")) {
                var terminal = new BlockPos(marker.x(), marker.y(), marker.z());
                var providerNode = node(CoreDriverPlatform.level(player), terminal.east(4));
                var cpuNode = node(CoreDriverPlatform.level(player), terminal.west(2));
                if (providerNode == null || cpuNode == null || providerNode.getGrid() == null
                        || cpuNode.getGrid() == null || providerNode.getGrid() == cpuNode.getGrid()) return;
                if (oldHistory.snapshot().stream().anyMatch(entry -> entry.active()
                        && oldIncidentIds.contains(entry.id()))) return;
                grid = cpuNode.getGrid();
                var splitId = ProfilerBridge.networkId(providerNode.getGrid());
                if (oldNetworkId.equals(splitId) && oldNetworkId.equals(ProfilerBridge.networkId(grid)))
                    throw new IllegalStateException("topology split retained one network identity");
                var splitHost = CoreDriverPlatform.level(player).getBlockEntity(terminal.west(2));
                if (!(splitHost instanceof CraftingBlockEntity craftingHost))
                    throw new IllegalStateException("split CPU menu host disappeared");
                MenuOpener.open(CraftingCPUMenu.TYPE, player, MenuLocators.forBlockEntity(craftingHost));
                if (CoreReadApi.stats(player, providerNode.getGrid(), AEItemKey.of(Items.SMOOTH_STONE)).isPresent()
                        || !CoreReadApi.incidents(player, providerNode.getGrid(), 0).isEmpty())
                    throw new IllegalStateException("wrong-grid Core read was authorized");
                var offThread = java.util.concurrent.CompletableFuture.supplyAsync(
                        () -> CoreReadApi.stats(player, grid, AEItemKey.of(Items.SMOOTH_STONE)).isPresent()
                                || !CoreReadApi.incidents(player, grid, 0).isEmpty());
                if (offThread.get(5, java.util.concurrent.TimeUnit.SECONDS))
                    throw new IllegalStateException("off-thread Core read was authorized");
                player.closeContainer();
                LOG.info("CORE_DRIVER topology split old={} cpu={} provider={} old_incident_closed=true",
                        oldNetworkId, ProfilerBridge.networkId(grid), splitId);
                PartHelper.setPart(CoreDriverPlatform.level(player), terminal.east(3), null, player,
                        AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
                if (providerNode.getGrid() != grid) providerConnection = GridHelper.createConnection(cpuNode, providerNode);
                phase = "TOPO_MERGE";
            }
            if (phase.equals("TOPO_MERGE")) {
                var terminal = new BlockPos(marker.x(), marker.y(), marker.z());
                var providerNode = node(CoreDriverPlatform.level(player), terminal.east(4));
                var cpuNode = node(CoreDriverPlatform.level(player), terminal.west(2));
                if (providerNode == null || cpuNode == null || providerNode.getGrid() != cpuNode.getGrid()) return;
                grid = cpuNode.getGrid();
                if (!cpu.isBusy()) throw new IllegalStateException("native CPU stopped before active cancellation");
                CoreDriverPlatform.cancel(cpu);
                cancelledAt = server.getTickCount();
                phase = "CHECK_CANCEL";
                LOG.info("CORE_DRIVER topology merge network={} active_job_cancelled=true", ProfilerBridge.networkId(grid));
            }
            if (phase.equals("CHECK_CANCEL") && server.getTickCount() >= cancelledAt + 20) {
                if (cpu.isBusy()) throw new IllegalStateException("native CPU remained busy after cancellation");
                var count = ProfilerBridge.stats(key).map(value -> value.sampleCount()).orElse(0);
                if (count != before) throw new IllegalStateException("cancelled native job added a sample");
                if (IssueService.history(grid).snapshot().stream().anyMatch(entry -> entry.active()
                        && entry.fault().output().equals(key.outputId())))
                    throw new IllegalStateException("native incident did not resolve after cancellation");
                phase = "DONE";
                LOG.info("CORE_DRIVER PASS cancellation topology_merge=true old_incident_closed=true sample_count={}", count);
            }
        } catch (Exception error) {
            var failedPhase = phase;
            phase = "FAILED";
            LOG.error("CORE_DRIVER FAIL phase={}", failedPhase, error);
        }
    }

    /** Test-driver observation only; never used by production. */
    public static String debugPhase() { return phase; }
    public static boolean debugIncidentActive() { return debugIncident && phase.equals("DEBUG_HOLD"); }
    public static void allowDebugRecovery() {
        if (marker != null && "debug".equals(marker.mode()) && phase.equals("DEBUG_HOLD"))
            debugRecoveryAllowed = true;
    }
    public static ServerPlayer debugPlayer() { return player; }
    public static IGrid debugGrid() { return grid; }
    public static ICraftingCPU debugCpu() { return cpu; }
    public static BlockPos debugTerminal() {
        return marker == null ? null : new BlockPos(marker.x(), marker.y(), marker.z());
    }

    private static appeng.api.networking.IGridNode node(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host)) return null;
        return Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
    }

    private static String planDiagnostics(ICraftingPlan calculated) {
        return "missing=" + calculated.missingItems().keySet().stream()
                .map(item -> item + "=" + calculated.missingItems().get(item)).toList()
                + " patternCount=" + calculated.patternTimes().size()
                + " stoneGrid=" + grid.getStorageService().getInventory().getAvailableStacks()
                        .get(AEItemKey.of(Items.STONE))
                + " stoneCache=" + grid.getStorageService().getCachedInventory().get(AEItemKey.of(Items.STONE))
                + " craftablePatterns=" + grid.getCraftingService()
                        .getCraftingFor(AEItemKey.of(Items.SMOOTH_STONE)).size();
    }

    static void detachProvider(ServerPlayer player, BlockPos terminal) {
        if (providerConnection != null) {
            providerConnection.destroy();
            providerConnection = null;
        }
        CoreDriverPlatform.level(player).setBlockAndUpdate(terminal.east(3), Blocks.AIR.defaultBlockState());
    }

    static void pumpOutput(ServerPlayer player, IGrid grid, BlockPos furnacePos) {
        if (!(CoreDriverPlatform.level(player).getBlockEntity(furnacePos) instanceof FurnaceBlockEntity furnace)) return;
        if (furnace.getItem(1).isEmpty()) furnace.setItem(1, new ItemStack(Items.COAL, 8));
        var output = furnace.getItem(2);
        if (output.isEmpty()) return;
        var inserted = grid.getStorageService().getInventory().insert(AEItemKey.of(output), output.getCount(),
                appeng.api.config.Actionable.MODULATE, IActionSource.ofPlayer(player));
        if (inserted > 0) {
            furnace.removeItem(2, (int) inserted);
            furnace.setChanged();
        }
    }

    private CoreDriverScenario() { }
}

