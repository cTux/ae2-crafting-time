package com.ctux.ae2craftingtime.testdriver;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.common.RepoSlot;
import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.api.parts.IPartHost;
import appeng.api.storage.ITerminalHost;
import com.ctux.ae2craftingtime.mc1201.TtcSortButton;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.StatsRequestContext;
import com.ctux.ae2craftingtime.testdriver.mixin.CraftAmountScreenAccessor;
import com.ctux.ae2craftingtime.testdriver.mixin.CraftConfirmMenuAccessor;
import com.ctux.ae2craftingtime.testdriver.mixin.MEStorageScreenAccessor;
import com.ctux.ae2craftingtime.testdriver.mixin.MouseHandlerAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class CraftPlanScenario {
    private static final Duration STEP_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration START_TIMEOUT = Duration.ofMinutes(10);
    private final Minecraft minecraft;
    private final NoSpaceScenario noSpace;
    private final StandardAe2Scenario standard;
    private final NoProviderScenario noProvider;
    private final NoPowerScenario noPower;
    private final ProviderDispatchStatusScenario providerDispatchStatus;
    private final ChanceOutputScenario chanceOutput;
    private final DriverOptions options;
    private final String driverFile;
    private final AddonCpuFixture<?> baseFixture;
    private final AddonCpuFixture<?> addonFixture;
    private final StableFrames<List<String>> stableRows = new StableFrames<>(3);
    private final LinkedHashMap<String, Boolean> checks = new LinkedHashMap<>();
    private final List<String> screenshots = new ArrayList<>();
    private final List<List<String>> orders = new ArrayList<>();
    private final List<List<String>> knownOrders = new ArrayList<>();
    private boolean sortMissingFirst = true;
    private ScenarioState state = ScenarioState.STARTING;
    private long stateStarted;
    private FixtureMarker marker;
    private int sortStage;
    private long lastFrame = -1;
    private DriverResult.Failure failure;
    private String networkId;
    private String outputId;
    private CompletableFuture<String> cpuCheck;
    private boolean clientCpuSelectionSent;
    private CompletableFuture<Boolean> nativePlanCheck;
    private CompletableFuture<Boolean> submitCheck;
    private CompletableFuture<String> planRequestCheck;
    private CompletableFuture<Integer> sampleCheck;
    private CompletableFuture<Boolean> restartCheck;
    private CompletableFuture<String> resumeCheck;
    private boolean freshAfterRestart;
    private boolean freshAfterCancellation;
    private CompletableFuture<Boolean> cancelCheck;
    private CompletableFuture<Boolean> providerCheck;
    private final WirelessTerminalFixture wirelessFixture;
    private final RequesterFixture requesterFixture;
    private final Ae2NetworkAnalyserFixture networkAnalyserFixture;
    private CompletableFuture<ItemStack> wirelessSetup;
    private CompletableFuture<ItemStack> networkAnalyserSetup;
    private boolean wirelessHoverStarted;
    private boolean wirelessOpenRequested;
    private final BlockTerminalReadiness blockTerminalReadiness = new BlockTerminalReadiness();
    private boolean amountSubmitted;
    private DispatchObservation.Snapshot addonDispatch;
    private boolean treeHoverStarted;
    private int treeNode;
    private boolean treeDetails;
    private boolean treeTooltip;
    private List<String> treeTargets;
    private StandardCraftFixture treeFixture;
    private CompletableFuture<Boolean> treeSetup;
    private final StatsInteraction treeStats = new StatsInteraction();
    private final ResourceFixtureClient resourceFixture;

    private static boolean keepNativeNeoEcoConfirmation;

    public static boolean keepNativeNeoEcoConfirmation() {
        return keepNativeNeoEcoConfirmation;
    }

    public CraftPlanScenario(Minecraft minecraft, DriverOptions options, String driverFile) {
        DispatchObservation.watch(null, null);
        keepNativeNeoEcoConfirmation = options.scenario().equals("neoeco-cpu")
                || options.scenario().equals("neoeco-fastpath-cpu") || options.scenario().equals("neoeco-status-cpu")
                || options.scenario().equals("neoeco-baseline-cpu");
        this.minecraft = minecraft;
        standard = StandardAe2Scenario.supports(options.scenario())
                ? new StandardAe2Scenario(options.scenario(), options.world(), options.output(),
                        options.connectedDedicated(), screenshots) : null;
        noSpace = NoSpaceScenario.SCENARIO.equals(options.scenario()) ? new NoSpaceScenario() : null;
        noPower = NoPowerScenario.SCENARIO.equals(options.scenario()) ? new NoPowerScenario() : null;
        noProvider = NoProviderScenario.SCENARIO.equals(options.scenario()) ? new NoProviderScenario() : null;
        providerDispatchStatus = ProviderDispatchStatusScenario.supports(options.scenario())
                ? new ProviderDispatchStatusScenario(options.scenario()) : null;
        chanceOutput = ChanceOutputScenario.SCENARIO.equals(options.scenario()) ? new ChanceOutputScenario() : null;
        this.options = options;
        this.driverFile = driverFile;
        resourceFixture = DriverOptions.isResourceScenario(options.scenario()) ? new ResourceFixtureClient(minecraft, options, driverFile) : null;
        baseFixture = resourceFixture == null && standard == null && noSpace == null && noProvider == null && noPower == null
                && providerDispatchStatus == null && chanceOutput == null ? DriverPlatform.baseFixture(options.scenario()) : null;
        addonFixture = resourceFixture == null ? AddonCpuFixture.create(options.scenario()) : null;
        wirelessFixture = WirelessTerminalFixture.create(options.scenario());
        requesterFixture = RequesterFixture.supports(options.scenario()) ? RequesterFixture.create() : null;
        networkAnalyserFixture = Ae2NetworkAnalyserFixture.SCENARIO.equals(options.scenario())
                ? new Ae2NetworkAnalyserFixture() : null;
        DriverResult.requiredChecks(options.scenario()).forEach(key -> checks.put(key, false));
    }

    public void tick() {
        if (resourceFixture != null) { resourceFixture.tick(); state = resourceFixture.state(); return; }
        if (state == ScenarioState.FAILED || state == ScenarioState.QUIT_REQUESTED) {
            return;
        }
        if (waitForUsableWorld(state, stateStarted, readyToStart())) {
            return;
        }
        var timeout = options.scenario().equals("standard-status-controls") ? Duration.ofMinutes(30)
                : state == ScenarioState.ADDON_CRAFT_SUBMITTED && addonFixture != null
                ? addonFixture.submittedCraftTimeout()
                : state == ScenarioState.STARTING || standard != null || noSpace != null || noProvider != null
                || noPower != null || providerDispatchStatus != null || chanceOutput != null ? START_TIMEOUT : STEP_TIMEOUT;
        if (elapsed().compareTo(timeout) > 0) {
            fail("timeout", state.name(), currentScreen());
            return;
        }
        try {
            if ("ae2wcwt-terminal".equals(options.scenario()) && minecraft.screen != null
                    && minecraft.screen.getClass().getName().equals("com.lhy.wcwt.client.gui.WcwtPracticeGuideScreen")) {
                // WCWT 1.4 opens its practice guide on first use. Return to the real terminal.
                minecraft.screen.onClose();
                return;
            }
            // Reload futures can complete while the loading overlay still covers the rendered screen.
            if (minecraft.getOverlay() != null) return;
            switch (state) {
                case STARTING -> start();
                case WORLD_READY -> openTerminal();
                case TERMINAL_OPEN -> selectTarget();
                case PLAN_OPEN -> openPlan();
                case PLAN_STABLE -> stabilizePlan();
                case ADDON_CPU_SELECTED -> submitAddonCraft();
                case ADDON_CRAFT_SUBMITTED -> {
                    if (resumingAddon()) awaitAddonRestart();
                    else awaitAddonSample();
                }
                case ADDON_SAMPLE_RECORDED -> {
                    if (checks.containsKey("status-active") && minecraft.screen == null)
                        reopenAddonTerminal();
                    else selectTarget(ScenarioState.ADDON_PLAN_OPEN);
                }
                case ADDON_PLAN_OPEN -> verifyAddonTtc();
                case BASE_CHECKED -> cycleSorts();
                case SORTS_CHECKED -> checkTooltip();
                case TOOLTIP_CHECKED -> writePass();
                case RESULT_WRITTEN -> requestQuit();
                default -> {
                }
            }
        } catch (Exception | LinkageError error) {
            error.printStackTrace();
            fail("exception", state.name(), ReportText.failure(error));
        }
    }

    public ScenarioState state() {
        return state;
    }

    private boolean resumingAddon() {
        return addonFixture != null && addonFixture.supportsRestart() && options.continuation() != null
                && !freshAfterRestart;
    }

    public DriverResult.Failure failure() {
        return failure;
    }

    boolean reconnectRequested() {
        if (resourceFixture != null) return resourceFixture.reconnectRequested();
        if (standard != null) return standard.reconnectRequested();
        return addonFixture != null && addonFixture.reconnectRequested();
    }

    void reconnected() {
        if (resourceFixture != null) resourceFixture.reconnected();
        else if (standard != null) standard.reconnected();
        else {
            addonFixture.reconnected();
            stateStarted = System.nanoTime();
        }
    }

    public long elapsedMillis() {
        return Duration.ofNanos(System.nanoTime() - stateStarted).toMillis();
    }

    private void start() throws IOException {
        if (!minecraft.getLanguageManager().getSelected().equals("en_us")) {
            minecraft.getLanguageManager().setSelected("en_us");
            minecraft.options.languageCode = "en_us";
            minecraft.reloadResourcePacks();
            return;
        }
        if (!readyToStart()) {
            return;
        }
        if (options.connectedDedicated()) {
            AdapterSmokePolicy.verifyRuntime(DriverPlatform.TARGET, options.scenario(),
                    minecraft.getLanguageManager().getSelected());
            var recurrence = options.scenario().equals("recurrent-plan");
            var variant = options.scenario().equals("stored-variant-plan");
            var recurrentState = recurrence ? RecurrentPlanControl.state() : null;
            var variantState = variant ? StoredVariantControl.state() : null;
            var state = recurrence ? new CpuListTtcControl.State(recurrentState.ready(), recurrentState.epoch(),
                    recurrentState.ack(), recurrentState.action(), recurrentState.phase(), recurrentState.x(),
                    recurrentState.y(), recurrentState.z(), "", "") : variant
                    ? new CpuListTtcControl.State(variantState.ready(), variantState.epoch(), variantState.ack(),
                            variantState.action(), "", variantState.x(), variantState.y(), variantState.z(), "", "")
                    : CpuListTtcControl.state();
            if (!state.ready()) return;
            marker = new FixtureMarker(1, "craft-plan", "ae2-crafting-time", options.world(),
                    new FixtureMarker.Position(state.x(), state.y(), state.z(), "NORTH"), "minecraft:smooth_stone");
            advance(ScenarioState.WORLD_READY);
            return;
        }
        var world = minecraft.gameDirectory.toPath().resolve("saves").resolve(options.world()).normalize();
        var saves = minecraft.gameDirectory.toPath().resolve("saves").normalize();
        if (!world.getParent().equals(saves)) {
            throw new IllegalArgumentException("world escapes saves directory");
        }
        if (!minecraft.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .toRealPath().equals(world.toRealPath())) {
            throw new IllegalArgumentException("running world is not the requested disposable fixture");
        }
        AdapterSmokePolicy.verifyRuntime(DriverPlatform.TARGET, options.scenario(),
                minecraft.getLanguageManager().getSelected());
        marker = FixtureMarker.read(world);
        if (!marker.disposableWorldId().equals(options.world())) {
            throw new IllegalArgumentException("fixture world ID mismatch");
        }
        if (CraftingTreeScenario.supports(options.scenario())) {
            if (treeFixture == null) {
                treeFixture = new StandardCraftFixture();
                treeFixture.holdFinalOutput = true;
                treeFixture.treePlan = true;
            }
            if (treeSetup == null) treeSetup = minecraft.getSingleplayerServer().submit(() -> treeFixture.prepare(
                    minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID()), marker));
            if (!treeSetup.isDone()) return;
            if (!treeSetup.join()) { treeSetup = null; return; }
            var terminal = treeFixture.terminal;
            marker = new FixtureMarker(1, "craft-plan", "ae2-crafting-time", options.world(),
                    new FixtureMarker.Position(terminal.getX(), terminal.getY(), terminal.getZ(), "NORTH"),
                    "minecraft:smooth_stone");
            outputId = marker.outputId();
            advance(ScenarioState.WORLD_READY);
            return;
        }
        if (standard != null || noSpace != null || noProvider != null || noPower != null
                || providerDispatchStatus != null || chanceOutput != null) {
            advance(ScenarioState.WORLD_READY);
            return;
        }
        // A restarting addon keeps the original grid and job in this same world.
        if (baseFixture != null && !resumingAddon() && !baseFixture.setup(minecraft, marker)) {
            return;
        }
        if (addonFixture != null && !addonFixture.setup(minecraft, marker)) {
            return;
        }
        if (addonFixture != null && checks.containsKey("capacity-rejected"))
            checks.put("capacity-rejected", addonFixture.admissionRejected());
        if (wirelessFixture != null && !setupWirelessTerminal()) {
            return;
        }
        if (networkAnalyserFixture != null && !setupNetworkAnalyser()) {
            return;
        }
        if (requesterFixture != null && !requesterFixture.setup(
                minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID()), marker)) {
            return;
        }
        outputId = addonFixture == null ? marker.outputId() : addonFixture.outputId(marker);
        if (resumingAddon()) {
            if (resumeCheck == null) {
                var server = minecraft.getSingleplayerServer();
                var playerId = minecraft.player.getUUID();
                resumeCheck = server.submit(() -> {
                    var player = server.getPlayerList().getPlayer(playerId);
                    return addonFixture.resumeRestartCheckpoint(player, options);
                });
            }
            if (!resumeCheck.isDone()) return;
            networkId = Objects.requireNonNull(resumeCheck.join(), "addon CPU reload did not restore matching job");
            checks.put("same-job", true);
            checks.put("estimate-restored", true);
            checks.put("no-fabricated-sample", true);
            advance(ScenarioState.ADDON_CRAFT_SUBMITTED);
            return;
        }
        advance(ScenarioState.WORLD_READY);
    }

    private void openTerminal() throws IOException {
        if (chanceOutput != null) {
            if (chanceOutput.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse)) {
                advance(ScenarioState.TERMINAL_OPEN);
                writePass();
            }
            return;
        }
        if (standard != null) {
            try {
                var complete = standard.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse);
                if (complete) {
                    advance(ScenarioState.TERMINAL_OPEN);
                    writePass();
                }
            } catch (Exception error) { throw new IllegalStateException("standard AE2 flow failed", error); }
            return;
        }
        if (noPower != null) {
            if (noPower.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse)) {
                advance(ScenarioState.TERMINAL_OPEN);
                writePass();
            }
            return;
        }
        if (noProvider != null) {
            if (noProvider.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse)) {
                advance(ScenarioState.TERMINAL_OPEN);
                writePass();
            }
            return;
        }
        if (noSpace != null) {
            if (noSpace.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse)) {
                advance(ScenarioState.TERMINAL_OPEN);
                writePass();
            }
            return;
        }
        if (providerDispatchStatus != null) {
            if (providerDispatchStatus.tick(minecraft, marker, checks, this::screenshotUnchecked, this::moveMouse)) {
                advance(ScenarioState.TERMINAL_OPEN);
                writePass();
            }
            return;
        }
        if (networkAnalyserFixture != null) {
            if (minecraft.screen != null) {
                if (minecraft.screen.getClass().getName().equals(Ae2NetworkAnalyserFixture.SCREEN)) {
                    advance(ScenarioState.TERMINAL_OPEN);
                }
                return;
            }
            if (minecraft.player.level().registryAccess().registryOrThrow(Registries.ITEM).getKey(minecraft.player.getMainHandItem().getItem()).toString()
                    .equals(Ae2NetworkAnalyserFixture.ITEM)) {
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
            }
            return;
        }
        if (requesterFixture != null) {
            if (minecraft.screen != null) {
                if (minecraft.screen.getClass().getName().equals(RequesterFixture.SCREEN)) {
                    advance(ScenarioState.TERMINAL_OPEN);
                }
                return;
            }
            var position = requesterFixture.position();
            minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(position), Direction.UP, position, false));
            return;
        }
        if (wirelessFixture != null) {
            if (minecraft.screen != null) {
                if (minecraft.screen.getClass().getName().equals(wirelessFixture.screenClass())) {
                    checks.put("screen", true);
                    advance(ScenarioState.TERMINAL_OPEN);
                }
                return;
            }
            if (!wirelessOpenRequested && minecraft.player.level().registryAccess().registryOrThrow(Registries.ITEM).getKey(minecraft.player.getMainHandItem().getItem())
                    .toString().equals(wirelessFixture.itemId())) {
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                wirelessOpenRequested = true;
            }
            return;
        }
        if (minecraft.screen instanceof MEStorageScreen<?>) {
            advance(ScenarioState.TERMINAL_OPEN);
            return;
        }
        if (minecraft.screen != null) {
            return;
        }
        var position = new BlockPos(marker.terminal().x(), marker.terminal().y(), marker.terminal().z());
        var face = Direction.valueOf(marker.terminal().face());
        var hit = new BlockHitResult(Vec3.atCenterOf(position).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)),
                face, position, false);
        var range = DriverPlatform.blockInteractionRange(minecraft);
        blockTerminalReadiness.tick(
                () -> prepareBlockTerminal(position, face, hit.getLocation(), range),
                () -> blockTerminalClientReady(position, face, hit.getLocation(), range),
                () -> {
                    var distance = minecraft.player.getEyePosition().distanceTo(hit.getLocation());
                    System.out.println("AE2CT terminal readiness client marker=" + position + " face=" + face
                            + " player=" + minecraft.player.position() + " distance=" + distance + " range=" + range
                            + " loaded=true action=use utc=" + Instant.now());
                    minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, hit);
                });
    }

    private CompletableFuture<Void> prepareBlockTerminal(BlockPos position, Direction face, Vec3 hit, double range) {
        var server = BlockTerminalReadiness.requirePresent(minecraft.getSingleplayerServer(),
                "fixture integrated server is unavailable");
        var playerId = minecraft.player.getUUID();
        return server.submit(() -> {
            var player = BlockTerminalReadiness.requirePresent(server.getPlayerList().getPlayer(playerId),
                    "fixture player is unavailable for terminal " + position);
            var blockEntity = player.serverLevel().getBlockEntity(position);
            BlockTerminalReadiness.requireTerminal(blockEntity instanceof IPartHost,
                    () -> ((IPartHost) blockEntity).getPart(face) instanceof ITerminalHost,
                    "fixture terminal is unavailable at " + position + " face=" + face);
            var before = player.getEyePosition().distanceTo(hit);
            var moved = BlockTerminalReadiness.moveIfOutsideReach(player.getEyePosition(), hit, range, () -> {
                var destination = BlockTerminalReadiness.standingPosition(position, face);
                player.teleportTo(destination.x, destination.y, destination.z);
            });
            var after = player.getEyePosition().distanceTo(hit);
            System.out.println("AE2CT terminal readiness server marker=" + position + " face=" + face
                    + " player=" + player.position() + " distanceBefore=" + before + " distanceAfter=" + after
                    + " range=" + range + " moved=" + moved + " utc=" + Instant.now());
        });
    }

    private boolean blockTerminalClientReady(BlockPos position, Direction face, Vec3 hit, double range) {
        return BlockTerminalReadiness.clientReady(minecraft.level, minecraft.player,
                () -> minecraft.level.isLoaded(position),
                () -> {
                    var blockEntity = minecraft.level.getBlockEntity(position);
                    return BlockTerminalReadiness.terminalPresent(blockEntity instanceof IPartHost,
                            () -> ((IPartHost) blockEntity).getPart(face) instanceof ITerminalHost);
                },
                () -> BlockTerminalReadiness.withinReach(minecraft.player.getEyePosition(), hit, range));
    }

    private void selectTarget() {
        selectTarget(ScenarioState.PLAN_OPEN);
    }

    private void selectTarget(ScenarioState next) {
        if (networkAnalyserFixture != null) {
            verifyNetworkAnalyser();
            return;
        }
        if (requesterFixture != null) {
            verifyRequester();
            return;
        }
        if (!(minecraft.screen instanceof MEStorageScreen<?> screen)) {
            return;
        }
        var repo = ((MEStorageScreenAccessor) screen).ae2craftingtime_test_driver$repo();
        var entry = TargetEntrySelection.firstCraftable(repo.getAllEntries(),
                candidate -> candidate.getWhat(), candidate -> candidate.isCraftable(),
                addonFixture == null ? null : addonFixture.exactOutputKey(), outputId,
                key -> key.getId().toString());
        if (entry == null) {
            return;
        }
        if (wirelessFixture != null) {
            var slot = screen.getMenu().slots.stream().filter(RepoSlot.class::isInstance).map(RepoSlot.class::cast)
                    .filter(candidate -> candidate.getEntry() == entry).findFirst().orElse(null);
            if (slot == null) {
                return;
            }
            if (!wirelessHoverStarted) {
                UiObservationStore.clearWirelessTooltip();
                moveMouse(screen.getGuiLeft() + slot.x + 8, screen.getGuiTop() + slot.y + 8);
                wirelessHoverStarted = true;
                return;
            }
            if (!wirelessTooltipReady(UiObservationStore.wirelessTooltip(), checks.containsKey("ttc-tooltip"))) {
                return;
            }
            if (checks.containsKey("ttc-tooltip")) {
                checks.put("ttc-tooltip", true);
            }
        }
        if (wirelessFixture != null) {
            screenshotUnchecked(wirelessFixture.screenshotPrefix() + "-terminal.png");
        }
        ((MEStorageScreenAccessor) screen).ae2craftingtime_test_driver$click(entry, 2, ClickType.CLONE);
        advance(next);
    }

    private void verifyRequester() {
        var snapshot = UiObservationStore.latest();
        if (snapshot == null || !snapshot.screen().equals(RequesterFixture.SCREEN)) {
            return;
        }
        if (options.scenario().equals(RequesterFixture.RECOVERY)) {
            try { verifyReadRecovery(snapshot, false); }
            catch (IOException failure) { throw new IllegalStateException("Cannot write recovery result", failure); }
            return;
        }
        checks.put("screen", true);
        checks.put("ttc-row", snapshot.text().stream().anyMatch(CraftPlanScenario::isResolvedTtc));
        checks.put("total-ttc", snapshot.text().stream()
                .anyMatch(text -> text.key().equals("text.ae2craftingtime.total_ttc")));
        checks.put("layout", LayoutValidator.validate(snapshot).isEmpty());
        if (checks.values().stream().allMatch(Boolean::booleanValue)) {
            screenshotUnchecked("merequester-screen.png");
            try {
                writePass();
            } catch (IOException error) {
                throw new IllegalStateException("cannot write ME Requester result", error);
            }
        }
    }

    private void verifyNetworkAnalyser() {
        if (networkAnalyserFixture.captured) {
            if (minecraft.screen != null) {
                minecraft.screen.onClose();
                return;
            }
            if (minecraft.player.containerMenu != minecraft.player.inventoryMenu) return;
            try {
                writePass();
            } catch (IOException error) {
                throw new IllegalStateException("cannot write AE2 Network Analyser result", error);
            }
            return;
        }
        var snapshot = UiObservationStore.latest();
        if (snapshot == null || !snapshot.screen().equals(Ae2NetworkAnalyserFixture.SCREEN)) {
            return;
        }
        checks.put("screen", snapshot.menu().equals(Ae2NetworkAnalyserFixture.MENU));
        checks.put("layout", snapshot.gui().x() >= 0 && snapshot.gui().y() >= 0
                && snapshot.gui().x() + snapshot.gui().width() <= snapshot.screenWidth()
                && snapshot.gui().y() + snapshot.gui().height() <= snapshot.screenHeight());
        if (checks.values().stream().allMatch(Boolean::booleanValue) && NetworkAnalyserCheck.populated()) {
            screenshotUnchecked("ae2networkanalyser-screen.png");
            networkAnalyserFixture.captured = true;
        }
    }

    private void openPlan() {
        if (minecraft.screen instanceof CraftAmountScreen amount) {
            if (amountSubmitted) return;
            if (addonFixture != null) addonFixture.configureAmount(amount);
            if (addonFixture != null && !retainAddonPlanRequest()) return;
            amountSubmitted = true;
            ((CraftAmountScreenAccessor) amount).ae2craftingtime_test_driver$next().onPress();
            return;
        }
        if (addonFixture == null ? minecraft.screen instanceof CraftConfirmScreen
                : addonFixture.isConfirmScreen(minecraft.screen)) {
            advance(ScenarioState.PLAN_STABLE);
        }
    }

    private void stabilizePlan() throws IOException {
        if (addonFixture != null && AelisPlanScenario.openNativePlan(minecraft)) return;
        if (CraftingTreeScenario.supports(options.scenario())) {
            verifyCraftingTree();
            return;
        }
        var snapshot = UiObservationStore.latest();
        if (addonFixture != null && !addonFixture.requiresPlanRows()) {
            stabilizeNativeAddonPlan(snapshot);
            return;
        }
        if (snapshot == null || snapshot.rows().stream().noneMatch(row -> row.outputId().equals(outputId))) {
            stableRows.reset();
            return;
        }
        if (addonFixture != null) {
            lastFrame = snapshot.frame();
            selectAddonCpu();
            return;
        }
        if (!stable(snapshot)) {
            return;
        }
        if (!options.scenario().equals("craft-plan")) {
            if (wirelessFixture != null) {
                checks.put("plan-ttc", snapshot.rows().stream().filter(row -> row.outputId().equals(outputId))
                        .flatMap(row -> row.description().stream())
                        .anyMatch(CraftPlanScenario::isResolvedTtc));
                screenshot(wirelessFixture.screenshotPrefix() + "-plan.png");
                writePass();
                return;
            }
            selectAddonCpu();
            return;
        }
        orders.add(SortObservation.sortableIds(snapshot.rows()));
        knownOrders.add(knownIds(snapshot));
        checks.put("screen", snapshot.screen().equals(CraftConfirmScreen.class.getName()));
        checks.put("ttc-row", snapshot.rows().stream().filter(row -> row.outputId().equals(outputId))
                .flatMap(row -> row.description().stream()).anyMatch(text -> text.key().equals("text.ae2craftingtime.ttc")));
        checks.put("layout", LayoutValidator.validate(snapshot).isEmpty());
        screenshot("craft-plan.png");
        clickSort(snapshot);
        advance(ScenarioState.BASE_CHECKED);
    }

    private void stabilizeNativeAddonPlan(UiSnapshot snapshot) throws IOException {
        var expected = addonFixture.confirmScreenName();
        var current = minecraft.screen == null ? "" : minecraft.screen.getClass().getName();
        if (!expected.equals(current) || snapshot == null || !expected.equals(snapshot.screen())
                || snapshot.frame() == lastFrame) return;
        if (nativePlanCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            nativePlanCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null || !(player.containerMenu instanceof appeng.menu.me.crafting.CraftConfirmMenu menu))
                    return false;
                var plan = ((CraftConfirmMenuAccessor) menu).ae2craftingtime_test_driver$result();
                if (plan == null) return false;
                var output = plan.finalOutput();
                if (plan.simulation() || output == null || !output.what().getId().toString().equals(outputId)
                        || output.amount() <= 0)
                    throw new IllegalStateException("native addon confirm has no executable " + outputId + " plan");
                return true;
            });
            return;
        }
        if (!nativePlanCheck.isDone()) return;
        var ready = nativePlanCheck.join();
        if (!nativePlanReady(expected, current, snapshot.screen(), snapshot.frame() != lastFrame, ready)) {
            nativePlanCheck = null;
            return;
        }
        lastFrame = snapshot.frame();
        screenshot("addon-native-plan.png");
        selectAddonCpu();
    }

    static boolean nativePlanReady(String expected, String current, String observed,
            boolean freshFrame, boolean executablePlan) {
        return expected.equals(current) && expected.equals(observed) && freshFrame && executablePlan;
    }

    private void verifyCraftingTree() throws IOException {
        if (options.scenario().equals(CraftingTreeScenario.RECOVERY) && minecraft.screen != null
                && minecraft.screen.getClass().getName().equals("mezz.jei.gui.recipes.RecipesGui")) {
            minecraft.screen.onClose();
            return;
        }
        var snapshot = UiObservationStore.latest();
        if (minecraft.screen instanceof CraftConfirmScreen screen) {
            if (!stable(snapshot)) {
                return;
            }
            var button = screen.children().stream()
                    .filter(child -> child.getClass().getName().endsWith(".ae2ct.gui.ChangeButton"))
                    .map(net.minecraft.client.gui.components.Button.class::cast).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Crafting Tree toolbar button is missing"));
            button.onPress();
            stableRows.reset();
            return;
        }
        if (snapshot == null || !CraftingTreeScenario.isScreen(snapshot.screen()) || snapshot.frame() == lastFrame) {
            return;
        }
        lastFrame = snapshot.frame();
        if (options.scenario().equals(CraftingTreeScenario.RECOVERY)) {
            verifyReadRecovery(snapshot, true);
            return;
        }
        if (treeTargets == null) {
            var pair = TreeAmountObservation.pair(snapshot.rows());
            // The screen can render its background before the tree arrives.
            if (pair.isEmpty()) return;
            treeTargets = pair;
        }
        var selectedOutput = treeTargets.get(treeNode);
        var target = snapshot.rows().stream().filter(row -> row.outputId().equals(selectedOutput)).findFirst();
        if (target.isEmpty() || (!treeDetails && !CraftingTreeScenario.nodeTtcDrawn(snapshot, target.get()))
                || !stableRows.observe(ids(snapshot))) {
            return;
        }
        checks.put("screen", true);
        checks.put("node-ttc", true);
        checks.put("layout", LayoutValidator.validate(snapshot).isEmpty());
        if (!treeHoverStarted) {
            screenshot("crafting-tree-screen-" + treeNode + ".png");
            moveMouse(target.get().cell().centerX(), target.get().cell().centerY());
            treeHoverStarted = true;
            stableRows.reset();
            return;
        }
        if (!treeTooltip && !CraftingTreeScenario.tooltipReady(snapshot)) {
            return;
        }
        if (!treeTooltip) {
            treeTooltip = true;
            checks.put("tooltip", true);
            screenshot("crafting-tree-tooltip-" + treeNode + ".png");
        }
        boolean reset = treeDetails;
        long amount = target.get().craftAmount();
        if (!treeStats.click(minecraft, snapshot, selectedOutput, reset, amount)) return;
        if (!reset) {
            var stats = com.ctux.ae2craftingtime.mc1201.ClientStats.CACHE.get(new ProfileKey(selectedOutput)).orElseThrow();
            if (!CraftingTreeScenario.fullChatRates(treeStats.received(), selectedOutput, amount,
                    com.ctux.ae2craftingtime.core.ThroughputNumbers.full(stats.amountPerMillisecond()),
                    com.ctux.ae2craftingtime.core.ThroughputNumbers.full(stats.amountPerSecond())))
                throw new IllegalStateException("Tree chat changed the selected node amount or full rates");
            treeDetails = true;
        }
        screenshot((reset ? "crafting-tree-reset-" : "crafting-tree-details-") + treeNode + ".png");
        treeStats.next();
        if (reset) {
            if (++treeNode < treeTargets.size()) {
                treeDetails = false;
                treeTooltip = false;
                treeHoverStarted = false;
                stableRows.reset();
            } else {
                checks.put("details", true);
                checks.put("full-chat-rates", true);
                checks.put("reset", true);
                writePass();
            }
        }
    }

    private void verifyReadRecovery(UiSnapshot snapshot, boolean tree) throws IOException {
        if (!stableRows.observe(ids(snapshot))) return;
        var target = snapshot.rows().stream().filter(row -> row.outputId().equals(outputId)).findFirst();
        if (tree ? target.isEmpty() : snapshot.itemCells().isEmpty()) return;
        checks.put("screen", true);
        checks.put("host-content", true);
        checks.put("overlay-absent", snapshot.badges().isEmpty() && snapshot.text().stream()
                .noneMatch(text -> text.key().startsWith("text.ae2craftingtime.")));
        checks.put("layout", snapshot.gui().x() >= 0 && snapshot.gui().y() >= 0
                && snapshot.gui().x() + snapshot.gui().width() <= snapshot.screenWidth()
                && snapshot.gui().y() + snapshot.gui().height() <= snapshot.screenHeight());
        if (!checks.get("overlay-absent") || !checks.get("layout")) return;
        if (!tree) {
            screenshot("read-recovery-screen.png");
            writePass();
            return;
        }
        if (!treeHoverStarted) {
            screenshot("read-recovery-screen.png");
            moveMouse(target.orElseThrow().cell().centerX(), target.orElseThrow().cell().centerY());
            treeHoverStarted = true;
            stableRows.reset();
            return;
        }
        if (!checks.get("tooltip")) {
            if (snapshot.tooltip().isEmpty() || snapshot.tooltip().stream()
                    .anyMatch(text -> text.key().startsWith("text.ae2craftingtime."))) return;
            checks.put("tooltip", true);
            screenshot("read-recovery-tooltip.png");
        }
        boolean reset = checks.get("details-ignored");
        if (!treeStats.clickWithoutStats(minecraft, snapshot, outputId, reset)) return;
        checks.put(reset ? "reset-ignored" : "details-ignored", true);
        screenshot(reset ? "read-recovery-reset.png" : "read-recovery-details.png");
        treeStats.next();
        if (reset) writePass();
    }

    private void selectAddonCpu() {
        if (!addonFixture.isConfirmScreen(minecraft.screen)) {
            return;
        }
        if (!clientCpuSelectionSent && addonFixture.selectCpuOnClient(minecraft)) {
            clientCpuSelectionSent = true;
            return;
        }
        if (cpuCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            boolean nativeClientSelection = clientCpuSelectionSent;
            cpuCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null || !(player.containerMenu instanceof appeng.menu.me.crafting.CraftConfirmMenu menu)) {
                    throw new IllegalStateException("server Crafting Plan menu is unavailable");
                }
                var context = StatsRequestContext.current(player);
                var accessor = (CraftConfirmMenuAccessor) menu;
                var cpu = addonFixture.cpu(player, context.grid());
                if (cpu != null) {
                    if (nativeClientSelection) {
                        if (accessor.ae2craftingtime_test_driver$selectedCpu() != cpu) return null;
                    } else {
                        accessor.ae2craftingtime_test_driver$selectedCpu(cpu);
                    }
                    var id = ProfilerBridge.networkId(context.grid());
                    if (!freshAfterRestart && !freshAfterCancellation)
                        ProfilerBridge.clearStats(new ProfileKey(id, outputId));
                    return id;
                }
                return null;
            });
        }
        if (!cpuCheck.isDone()) {
            return;
        }
        networkId = cpuCheck.join();
        if (networkId == null) {
            cpuCheck = null;
            return;
        }
        checks.put("cpu-selected", true);
        advance(ScenarioState.ADDON_CPU_SELECTED);
    }

    private void submitAddonCraft() throws IOException {
        if (needsVisibleCpuSelection(clientCpuSelectionSent, checks)) {
            if (!addonFixture.visibleCpuSelection(minecraft, outputId, lastFrame, this::screenshotUnchecked)) return;
            lastFrame = UiObservationStore.latest().frame();
            checks.put("cpu-selected-visible", true);
        }
        if (submitCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            submitCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null || !(player.containerMenu instanceof appeng.menu.me.crafting.CraftConfirmMenu menu)) {
                    throw new IllegalStateException("server Crafting Plan menu is unavailable");
                }
                var plan = ((CraftConfirmMenuAccessor) menu).ae2craftingtime_test_driver$result();
                if (plan == null) {
                    throw new IllegalStateException("server Crafting Plan result is unavailable");
                }
                if (plan.simulation()) {
                    var missing = new ArrayList<String>();
                    for (var entry : plan.missingItems()) {
                        missing.add(entry.getKey().getId() + "=" + entry.getLongValue());
                    }
                    throw new IllegalStateException("server Crafting Plan is a simulation; missing=" + missing);
                }
                DispatchObservation.watch(networkId, outputId);
                addonFixture.startCraft(player, menu);
                return true;
            });
        }
        if (submitCheck.isDone()) {
            submitCheck.join();
            advance(ScenarioState.ADDON_CRAFT_SUBMITTED);
        }
    }

    private void awaitAddonSample() throws IOException {
        if (options.scenario().equals("neoeco-baseline-cpu")) {
            if (addonFixture.verifyAfterSample(minecraft, this::screenshotUnchecked)) {
                checks.put("unprofiled-native-craft", true);
                writePass();
            }
            return;
        }
        if (sampleCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            sampleCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null) throw new IllegalStateException("fixture player is unavailable");
                var nativeEvidence = addonFixture.nativeEvidence(player, StatsRequestContext.current(player).grid());
                if (nativeEvidence != null) {
                    try {
                        Files.createDirectories(options.output());
                        Files.writeString(options.output().resolve("native-cpu-observation.json"), nativeEvidence);
                    } catch (IOException error) {
                        throw new IllegalStateException("cannot retain native CPU observation", error);
                    }
                }
                return ProfilerBridge.stats(new ProfileKey(networkId, outputId))
                        .map(stats -> stats.sampleCount()).orElse(0);
            });
        }
        if (!sampleCheck.isDone()) {
            return;
        }
        int count = sampleCheck.join();
        if (addonFixture.supportsProviderBlock() && !checks.get("provider-blocked")
                && checks.get("status-active") && addonFixture.nativeActive()) {
            if (count != 0 || DispatchObservation.snapshot().dispatched() != 0)
                throw new IllegalStateException("blocked native provider dispatched before release");
            if (providerCheck == null) {
                var server = minecraft.getSingleplayerServer();
                var playerId = minecraft.player.getUUID();
                providerCheck = server.submit(() -> addonFixture.releaseBlockedProvider(
                        server.getPlayerList().getPlayer(playerId), networkId, outputId));
            }
            if (!providerCheck.isDone()) return;
            if (!providerCheck.join()) { providerCheck = null; sampleCheck = null; return; }
            checks.put("provider-blocked", true);
            sampleCheck = null;
            return;
        }
        if (addonFixture.supportsCancelFollowUp() && !freshAfterCancellation
                && count == 1 && checks.get("status-active") && addonFixture.nativeActive()) {
            if (cancelCheck == null) {
                var server = minecraft.getSingleplayerServer();
                var playerId = minecraft.player.getUUID();
                cancelCheck = server.submit(() -> addonFixture.cancelForFreshJob(
                        server.getPlayerList().getPlayer(playerId), networkId, outputId));
            }
            if (!cancelCheck.isDone()) return;
            if (!cancelCheck.join()) { cancelCheck = null; sampleCheck = null; return; }
            if (!addonFixture.optionChecked())
                throw new IllegalStateException("addon option cycle was not verified before cancellation");
            checks.put("options-off-on", true);
            checks.put("cancelled-job", true);
            checks.put("status-active", false);
            freshAfterCancellation = true;
            sampleCheck = null;
            minecraft.setScreen(null);
            advance(ScenarioState.WORLD_READY);
            return;
        }
        if (addonFixture.supportsRestart() && !freshAfterRestart && options.continuation() == null
                && count == addonFixture.restartSampleBaseline() && checks.get("status-active")
                && addonFixture.nativeActive()) {
                if (restartCheck == null) {
                    var server = minecraft.getSingleplayerServer();
                    restartCheck = server.submit(() -> addonFixture.writeRestartCheckpoint(
                            options.output().resolve("addon-cpu-restart-continuation.json"), options, networkId));
                }
                if (!restartCheck.isDone()) return;
                if (restartCheck.join()) {
                    cleanup();
                    minecraft.stop();
                    advance(ScenarioState.QUIT_REQUESTED);
                    return;
                }
                restartCheck = null;
        }
        if (count <= (freshAfterRestart || freshAfterCancellation ? 1 : 0)) {
            if (checks.containsKey("status-active")
                    && !checks.get("status-active") && addonFixture.nativeActive()) {
                observeAddonStatus(false);
                sampleCheck = null;
                return;
            }
            if (addonFixture.nativeCompleted())
                throw new IllegalStateException("native addon craft completed with accepted output but no profiling sample; see native-cpu-observation.json");
            sampleCheck = null;
            return;
        }
        var observed = DispatchObservation.snapshot();
        if (!addonFixture.readyForPass(observed)) {
            sampleCheck = null;
            return;
        }
        int expectedSamples = addonFixture.expectedSampleCount(freshAfterRestart || freshAfterCancellation);
        if (expectedSamples > 0 && count != expectedSamples)
            throw new IllegalStateException("native addon craft recorded " + count
                    + " samples; expected " + expectedSamples + " for accepted output");
        addonFixture.verifyDispatch(observed);
        AdapterSmokePolicy.verifyCpu(DriverPlatform.TARGET, options.scenario(), observed);
        addonDispatch = observed;
        if (checks.containsKey("status-active") && !checks.get("status-completed")) {
            if (!checks.get("status-active"))
                throw new IllegalStateException("native addon worker completed before active Status was observed");
            if (!addonFixture.nativeCompleted() || !observeAddonStatus(true)) {
                sampleCheck = null;
                return;
            }
        }
        checks.put("job-accepted", true);
        checks.put("dispatch-amount", true);
        checks.put("returned-amount", true);
        checks.put("job-finished", true);
        checks.put("profile-sample", true);
        if (freshAfterCancellation) {
            if (!addonFixture.sameWorkerNewJob())
                throw new IllegalStateException("fresh addon job did not use the same native worker");
            checks.put("same-worker-new-job", true);
            checks.put("fresh-sample", true);
        }
        if (freshAfterRestart) {
            checks.put("fresh-job", true);
            checks.put("fresh-sample", true);
        }
        stableRows.reset();
        advance(ScenarioState.ADDON_SAMPLE_RECORDED);
    }

    private void awaitAddonRestart() throws IOException {
        if (sampleCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            sampleCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                var evidence = addonFixture.nativeEvidence(player, StatsRequestContext.current(player).grid());
                if (evidence != null) {
                    try {
                        Files.createDirectories(options.output());
                        Files.writeString(options.output().resolve("native-cpu-observation.json"), evidence);
                    } catch (IOException error) { throw new IllegalStateException(error); }
                }
                return ProfilerBridge.stats(new ProfileKey(networkId, outputId))
                        .map(stats -> stats.sampleCount()).orElse(0);
            });
        }
        if (!sampleCheck.isDone()) return;
        if (sampleCheck.join() != addonFixture.restartSampleBaseline())
            throw new IllegalStateException("restored addon job fabricated a timing sample from pre-reload work");
        if (!checks.get("status-active") && addonFixture.nativeActive()) observeAddonStatus(false);
        if (addonFixture.nativeCompleted()) {
            if (!checks.get("status-active"))
                throw new IllegalStateException("restored addon job completed before active native Status was visible");
            if (!observeAddonStatus(true)) { sampleCheck = null; return; }
            if (!addonFixture.restoredGraphAdvanced())
                throw new IllegalStateException("restored addon graph did not advance on accepted output");
            checks.put("native-complete", true);
            checks.put("restored-graph-advanced", true);
            checks.put("status-active", false);
            checks.put("status-completed", false);
            freshAfterRestart = true;
            sampleCheck = null;
            minecraft.setScreen(null);
            advance(ScenarioState.WORLD_READY);
            return;
        }
        sampleCheck = null;
    }

    private boolean observeAddonStatus(boolean completed) {
        if (minecraft.screen == null) {
            reopenAddonTerminal();
            return false;
        }
        if (!addonFixture.observeNativeStatus(minecraft, outputId, completed, lastFrame, this::screenshotUnchecked))
            return false;
        checks.put(completed ? "status-completed" : "status-active", true);
        lastFrame = UiObservationStore.latest().frame();
        return true;
    }

    private void reopenAddonTerminal() {
        var pos = new BlockPos(marker.terminal().x(), marker.terminal().y(), marker.terminal().z());
        var face = Direction.valueOf(marker.terminal().face());
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)),
                        face, pos, false));
    }

    private void verifyAddonTtc() throws IOException {
        if (addonFixture != null && AelisPlanScenario.openNativePlan(minecraft)) return;
        if (checks.getOrDefault("ttc-after-sample", false)) {
            if (addonFixture.verifyAfterSample(minecraft, this::screenshotUnchecked)) writePass();
            return;
        }
        if (minecraft.screen instanceof CraftAmountScreen amount) {
            if (amountSubmitted) return;
            if (addonFixture != null) addonFixture.configureAmount(amount);
            if (addonFixture != null && !retainAddonPlanRequest()) return;
            amountSubmitted = true;
            ((CraftAmountScreenAccessor) amount).ae2craftingtime_test_driver$next().onPress();
            return;
        }
        var snapshot = UiObservationStore.latest();
        if (!(minecraft.screen instanceof CraftConfirmScreen) && (addonFixture == null
                || !addonFixture.isConfirmScreen(minecraft.screen))
                || snapshot == null || snapshot.frame() == lastFrame) {
            return;
        }
        lastFrame = snapshot.frame();
        var resolved = snapshot.rows().stream()
                .filter(row -> row.outputId().equals(outputId))
                .flatMap(row -> row.description().stream())
                .anyMatch(CraftPlanScenario::isResolvedTtc);
        if (!resolved) {
            return;
        }
        if (!addonFixture.observePlanPresentation(minecraft, snapshot.frame(), this::screenshotUnchecked)) return;
        checks.put("ttc-after-sample", true);
        screenshot(options.scenario().replace("-cpu", "") + "-profiled-plan.png");
        if (addonFixture.verifyAfterSample(minecraft, this::screenshotUnchecked)) writePass();
    }

    private boolean retainAddonPlanRequest() {
        if (planRequestCheck == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            planRequestCheck = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null) throw new IllegalStateException("fixture player is unavailable");
                return addonFixture.planRequestEvidence(player);
            });
            return false;
        }
        if (!planRequestCheck.isDone()) return false;
        var evidence = planRequestCheck.join();
        planRequestCheck = null;
        if (evidence == null && addonFixture.exactOutputKey() != null) return false;
        if (evidence != null) {
            try {
                Files.createDirectories(options.output());
                Files.writeString(options.output().resolve("native-plan-requests.json"), evidence);
            } catch (IOException error) {
                throw new IllegalStateException("cannot retain native Plan request", error);
            }
        }
        return true;
    }

    private void cycleSorts() {
        var snapshot = UiObservationStore.latest();
        if (!stable(snapshot)) {
            return;
        }
        orders.add(SortObservation.sortableIds(snapshot.rows()));
        knownOrders.add(knownIds(snapshot));
        sortMissingFirst &= SortObservation.missingFirst(snapshot.rows());
        sortStage++;
        screenshotUnchecked("craft-plan-sort-" + sortStage + ".png");
        if (sortStage < 3) {
            clickSort(snapshot);
            stableRows.reset();
            return;
        }
        var ascending = knownOrders.get(2);
        var descending = knownOrders.get(3);
        checks.put("sort-cycle", sortMissingFirst && SortObservation.valid(
                orders.get(1), orders.get(2), orders.get(3), ascending, descending));
        var target = snapshot.rows().stream().filter(row -> row.outputId().equals(outputId)).findFirst()
                .orElseThrow(() -> new IllegalStateException("target row is not visible"));
        moveMouse(target.cell().centerX(), target.cell().centerY());
        stableRows.reset();
        advance(ScenarioState.SORTS_CHECKED);
    }

    private void checkTooltip() throws IOException {
        var snapshot = UiObservationStore.latest();
        if (!stable(snapshot)) {
            return;
        }
        checks.put("tooltip", snapshot.tooltip().stream().anyMatch(text -> text.key().equals("text.ae2craftingtime.details_hint"))
                && snapshot.tooltip().stream().anyMatch(text -> text.key().equals("text.ae2craftingtime.reset_hint")));
        checks.put("total-ttc", snapshot.text().stream()
                .anyMatch(text -> text.key().equals("text.ae2craftingtime.total_ttc")));
        screenshot("craft-plan-tooltip.png");
        advance(ScenarioState.TOOLTIP_CHECKED);
    }

    private void writePass() throws IOException {
        AdapterSmokePolicy.verifyRuntime(DriverPlatform.TARGET, options.scenario(),
                minecraft.getLanguageManager().getSelected());
        cleanup();
        var failed = checks.entrySet().stream().filter(entry -> !entry.getValue()).map(java.util.Map.Entry::getKey)
                .toList();
        if (!failed.isEmpty()) {
            fail("check_failed", "all checks true", String.join(",", failed));
            return;
        }
        AtomicResultWriter.write(options.output(), result(true, "PASS", null));
        advance(ScenarioState.RESULT_WRITTEN);
    }

    private void requestQuit() {
        if (standard != null) standard.releaseKeys();
        if (providerDispatchStatus != null) {
            var cleanupFailure = providerDispatchStatus.cleanup(minecraft);
            if (cleanupFailure != null) throw new IllegalStateException(cleanupFailure);
        }
        treeStats.releaseKeys();
        if (!options.interactive()) {
            minecraft.stop();
        }
        advance(ScenarioState.QUIT_REQUESTED);
    }

    void cleanup() {
        keepNativeNeoEcoConfirmation = false;
        if (standard != null) standard.cleanup();
        if (addonFixture != null) addonFixture.cleanupClient();
    }
    void cleanup(ServerPlayer player) {
        if (addonFixture != null) addonFixture.cleanup(player);
    }

    private void fail(String code, String expected, String observed) {
        try { cleanup(); }
        catch (RuntimeException error) { observed += "; client cleanup: " + ReportText.failure(error); }
        if (standard != null) standard.releaseKeys();
        if (providerDispatchStatus != null) {
            var cleanupFailure = providerDispatchStatus.cleanup(minecraft);
            if (cleanupFailure != null) observed += "; " + cleanupFailure;
        }
        treeStats.releaseKeys();
        failure = new DriverResult.Failure(state.name(), code, ReportText.safe(expected), ReportText.safe(observed));
        advance(ScenarioState.FAILED);
        try {
            screenshot("failure.png");
        } catch (IOException ignored) {
        }
        try {
            AtomicResultWriter.write(options.output(), result(false, "FAIL", failure));
        } catch (IOException ignored) {
        }
        if (!options.interactive()) {
            minecraft.stop();
        }
    }

    private DriverResult result(boolean complete, String value, DriverResult.Failure resultFailure) {
        return new DriverResult(1, complete, driverFile, DriverPlatform.TARGET, options.profile(), options.scenario(), value,
                minecraft.getLanguageManager().getSelected(),
                AdapterSmokePolicy.selectedAdapters(),
                addonFixture == null ? null : addonDispatch == null ? DispatchObservation.snapshot() : addonDispatch,
                checks, screenshots, resultFailure);
    }

    static boolean wirelessTooltipReady(List<UiSnapshot.ObservedText> tooltip, boolean requireTtc) {
        return !tooltip.isEmpty() && (!requireTtc || tooltip.stream().anyMatch(CraftPlanScenario::isResolvedTtc));
    }

    static boolean renderedPlan(UiSnapshot snapshot) {
        return snapshot != null && snapshot.text().stream()
                .anyMatch(text -> text.key().equals("text.ae2craftingtime.total_ttc"));
    }

    static String planReadiness(UiSnapshot snapshot, String outputId) {
        if (snapshot == null) return "target=false total=false waiting=frame";
        boolean target = snapshot.rows().stream().anyMatch(row -> row.outputId().equals(outputId));
        boolean total = renderedPlan(snapshot);
        return "target=" + target + " total=" + total + " waiting="
                + (!target ? "target" : !total ? "total-ttc" : "stable-rows");
    }

    private boolean stable(UiSnapshot snapshot) {
        if (!renderedPlan(snapshot)) {
            stableRows.reset();
            return false;
        }
        if (snapshot.frame() == lastFrame) {
            return false;
        }
        lastFrame = snapshot.frame();
        return stableRows.observe(snapshot.rows().stream().map(UiSnapshot.Row::outputId).toList());
    }

    private static List<String> ids(UiSnapshot snapshot) {
        return snapshot.rows().stream().map(UiSnapshot.Row::outputId).toList();
    }

    private static List<String> knownIds(UiSnapshot snapshot) {
        return snapshot.rows().stream()
                .filter(row -> row.description().stream().anyMatch(text -> text.key().equals("text.ae2craftingtime.ttc")))
                .map(UiSnapshot.Row::outputId).toList();
    }

    private void clickSort(UiSnapshot snapshot) {
        var button = minecraft.screen.children().stream().filter(TtcSortButton.class::isInstance)
                .map(TtcSortButton.class::cast).findFirst()
                .orElseThrow(() -> new IllegalStateException("TTC sort button is missing"));
        ((net.minecraft.client.gui.components.AbstractButton) button).onPress();
        moveMouse(snapshot.gui().x() - 8, snapshot.gui().y() - 8);
        stableRows.reset();
    }

    private void moveMouse(int guiX, int guiY) {
        var window = minecraft.getWindow();
        var rawX = guiX * (double) window.getScreenWidth() / window.getGuiScaledWidth();
        var rawY = guiY * (double) window.getScreenHeight() / window.getGuiScaledHeight();
        ((MouseHandlerAccessor) minecraft.mouseHandler).ae2craftingtime_test_driver$move(
                window.getWindow(), rawX, rawY);
    }

    private void screenshot(String name) throws IOException {
        Files.createDirectories(options.output());
        var window = minecraft.getWindow();
        var snapshot = CaptureEvidence.snapshot(UiObservationStore.latest(), minecraft.screen == null ? "world" : minecraft.screen.getClass().getName(),
                window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale(), TestDriverRuntime.renderedFrames);
        long started = System.nanoTime();
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            image.writeToFile(options.output().resolve(name));
            CaptureEvidence.write(options.output().resolve(name), options, snapshot, image.getWidth(), image.getHeight(),
                    TestDriverRuntime.renderedFrames, (org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER) + " " + org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION)), started);
        }
        screenshots.add(name);
    }

    private void screenshotUnchecked(String name) {
        try {
            screenshot(name);
        } catch (IOException error) {
            throw new IllegalStateException("cannot save test-driver screenshot", error);
        }
    }

    private boolean setupWirelessTerminal() {
        if (wirelessSetup == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            wirelessSetup = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null) {
                    throw new IllegalStateException("fixture player is unavailable");
                }
                return wirelessFixture.setup(player, marker);
            });
        }
        if (!wirelessSetup.isDone()) {
            return false;
        }
        var stack = wirelessSetup.join();
        if (stack == null) {
            wirelessSetup = null;
            return false;
        }
        minecraft.player.getInventory().selected = 0;
        minecraft.player.getInventory().setItem(0, stack.copy());
        return true;
    }

    private boolean setupNetworkAnalyser() {
        if (networkAnalyserSetup == null) {
            var server = minecraft.getSingleplayerServer();
            var playerId = minecraft.player.getUUID();
            networkAnalyserSetup = server.submit(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null) {
                    throw new IllegalStateException("fixture player is unavailable");
                }
                return networkAnalyserFixture.setup(player, marker);
            });
        }
        if (!networkAnalyserSetup.isDone()) {
            return false;
        }
        var stack = networkAnalyserSetup.join();
        minecraft.player.getInventory().selected = 0;
        minecraft.player.getInventory().setItem(0, stack.copy());
        return true;
    }

    static boolean isResolvedTtc(UiSnapshot.ObservedText text) {
        return text.key().equals("text.ae2craftingtime.ttc")
                && !text.arguments().contains("text.ae2craftingtime.collecting_data");
    }

    private void advance(ScenarioState next) {
        if (!ScenarioFlow.allows(state, next, options.scenario())) {
            throw new IllegalStateException("invalid scenario transition " + state + " -> " + next);
        }
        if (state == ScenarioState.ADDON_CRAFT_SUBMITTED && next == ScenarioState.WORLD_READY)
            resetAddonAttempt();
        System.out.println("AE2CT phase " + java.time.Instant.now() + " case=" + options.scenario()
                + " from=" + state + " to=" + next + " durationNanos=" + elapsed().toNanos());
        amountSubmitted = false;
        state = next;
        stateStarted = System.nanoTime();
    }

    private void resetAddonAttempt() {
        blockTerminalReadiness.reset();
        cpuCheck = null;
        clientCpuSelectionSent = false;
        nativePlanCheck = null;
        submitCheck = null;
        planRequestCheck = null;
        sampleCheck = null;
        restartCheck = null;
        resumeCheck = null;
        cancelCheck = null;
        providerCheck = null;
        resetAddonSelectionChecks(checks);
        stableRows.reset();
    }

    static void resetAddonSelectionChecks(java.util.Map<String, Boolean> checks) {
        if (checks.containsKey("cpu-selected")) checks.put("cpu-selected", false);
        if (checks.containsKey("cpu-selected-visible")) checks.put("cpu-selected-visible", false);
    }

    static boolean needsVisibleCpuSelection(boolean clientActionSent, java.util.Map<String, Boolean> checks) {
        return clientActionSent && !checks.getOrDefault("cpu-selected-visible", false);
    }

    private Duration elapsed() {
        var now = System.nanoTime();
        stateStarted = startTime(stateStarted, now);
        return Duration.ofNanos(now - stateStarted);
    }

    static long startTime(long started, long now) {
        return started == 0 ? now : started;
    }

    static boolean waitForUsableWorld(ScenarioState state, long started, boolean ready) {
        return state == ScenarioState.STARTING && started == 0 && !ready;
    }

    private boolean readyToStart() {
        return readyToStart(minecraft.getOverlay() != null, minecraft.screen != null,
                minecraft.level != null, minecraft.player != null, minecraft.gameMode != null,
                options.connectedDedicated(), minecraft.getSingleplayerServer() != null,
                minecraft.getCurrentServer() != null);
    }

    static boolean readyToStart(boolean overlayPresent, boolean screenPresent, boolean levelPresent,
            boolean playerPresent, boolean gameModePresent, boolean connectedDedicated,
            boolean localServerPresent, boolean remoteServerPresent) {
        return !overlayPresent && !screenPresent && levelPresent && playerPresent && gameModePresent
                && (connectedDedicated ? !localServerPresent && remoteServerPresent
                        : localServerPresent && !remoteServerPresent);
    }

    private String currentScreen() {
        if (standard != null) return standard.checkpoint() + " screen=" + (minecraft.screen == null ? "none" : minecraft.screen.getClass().getName());
        if (minecraft.screen == null) {
            return "none";
        }
        var screen = minecraft.screen.getClass().getName();
        var snapshot = UiObservationStore.latest();
        return state == ScenarioState.PLAN_STABLE ? screen + " " + planReadiness(snapshot, outputId) : screen;
    }

    String checkpoint() {
        if (resourceFixture != null) return resourceFixture.checkpoint();
        return "state=" + state + " " + currentScreen()
                + (baseFixture == null ? "" : " base=" + baseFixture.setupCheckpoint())
                + (addonFixture == null ? "" : " addon=" + addonFixture.setupCheckpoint());
    }

    static final class BlockTerminalReadiness {
        private CompletableFuture<Void> serverReadiness;
        private boolean interactionRequested;

        void reset() {
            serverReadiness = null;
            interactionRequested = false;
        }

        static <T> T requirePresent(T value, String message) {
            if (value == null) throw new IllegalStateException(message);
            return value;
        }

        static boolean terminalPresent(boolean hostPresent, BooleanSupplier partPresent) {
            return hostPresent && partPresent.getAsBoolean();
        }

        static void requireTerminal(boolean hostPresent, BooleanSupplier partPresent, String message) {
            if (!terminalPresent(hostPresent, partPresent)) throw new IllegalStateException(message);
        }

        static boolean clientReady(Object level, Object player, BooleanSupplier chunkLoaded,
                BooleanSupplier terminalPresent, BooleanSupplier withinReach) {
            return level != null && player != null && chunkLoaded.getAsBoolean()
                    && terminalPresent.getAsBoolean() && withinReach.getAsBoolean();
        }

        void tick(Supplier<CompletableFuture<Void>> prepareServer, BooleanSupplier clientReady,
                Runnable interact) {
            if (serverReadiness == null) {
                serverReadiness = Objects.requireNonNull(prepareServer.get(), "terminal readiness future");
                return;
            }
            if (!serverReadiness.isDone()) return;
            serverReadiness.join();
            if (interactionRequested || !clientReady.getAsBoolean()) return;
            interactionRequested = true;
            interact.run();
        }

        static boolean withinReach(Vec3 eye, Vec3 hit, double range) {
            return !outsideReach(eye, hit, range);
        }

        static boolean outsideReach(Vec3 eye, Vec3 hit, double range) {
            return eye.distanceToSqr(hit) > range * range;
        }

        static boolean moveIfOutsideReach(Vec3 eye, Vec3 hit, double range, Runnable move) {
            if (!outsideReach(eye, hit, range)) return false;
            move.run();
            return true;
        }

        static Vec3 standingPosition(BlockPos terminal, Direction face) {
            return Vec3.atCenterOf(terminal).add(face.getStepX() * 2.0, face.getStepY() * 2.0 - 1.5,
                    face.getStepZ() * 2.0);
        }
    }

}
