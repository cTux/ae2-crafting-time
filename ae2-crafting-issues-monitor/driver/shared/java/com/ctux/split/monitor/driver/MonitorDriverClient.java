package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorHighlightClient;
import com.ctux.monitor.MonitorMenu;
import com.ctux.monitor.MonitorScreen;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import org.slf4j.LoggerFactory;

/** Uses the real Monitor screen actions and native client packet receiver. */
public final class MonitorDriverClient {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2issuesmonitordriver");
    private static final boolean ACTIVE = "monitor-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static final String CASE = System.getProperty("ae2issuesmonitor.test.case", "");
    private static final Path OUTPUT = ACTIVE ? Path.of(System.getProperty("ae2craftingtime.test.output")) : null;
    private static final Path SERVER_OUTPUT = ACTIVE ? Path.of(System.getProperty(
            "ae2issuesmonitor.test.serverOutput", System.getProperty("ae2craftingtime.test.output"))) : null;
    private static final List<String> SHOTS = new ArrayList<>();
    private static final List<java.util.concurrent.CompletableFuture<Void>> CAPTURES = new ArrayList<>();
    private static int stage;
    private static int ticks;
    private static int expectedOffset = 1;
    private static int observedStage = -1;
    private static int stageFrames;
    private static boolean stopped;
    private static boolean receivedHighlight;
    private static boolean chapterNavigated;
    private static boolean chapterSearchVisible;
    private static int aimedFrames;
    private static boolean privacyRequested;
    private static int hoverFrames;
    private static Screen guideScreen;
    private static boolean guidePageCaptured;
    private static boolean searchQueryEntered;

    private MonitorDriverClient() { }

    public static void initialize() {
        if (ACTIVE) MonitorDriverPlatform.register();
    }

    static void resetInitialDeadline() {
        if (ACTIVE && !stopped && stage == 0) ticks = 0;
    }

    public static void tick() {
        if (!ACTIVE || stopped) return;
        var client = Minecraft.getInstance();
        if (++ticks > 2600) { fail("Client timed out at stage " + stage); return; }
        try {
            var serverFailure = SERVER_OUTPUT.resolve("monitor-server-failure.json");
            if (Files.isRegularFile(serverFailure))
                throw new IllegalStateException("Monitor server failed: " +
                        JsonParser.parseString(Files.readString(serverFailure)).getAsJsonObject()
                                .get("failure").getAsString());
            if (client.player == null || client.level == null) return;
            if (stage != observedStage) {
                observedStage = stage;
                stageFrames = 0;
                return;
            }
            if (++stageFrames < 8) return;
            var receiptPath = SERVER_OUTPUT.resolve("monitor-server-" + client.player.getUUID() + ".json");
            if (!Files.isRegularFile(receiptPath)) return;
            var receipt = JsonParser.parseString(Files.readString(receiptPath)).getAsJsonObject();
            if (!receipt.get("pass").getAsBoolean() || !CASE.equals(receipt.get("case").getAsString()))
                throw new IllegalStateException("Monitor server receipt is invalid for this case");
            if (stage == 0) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(2) != 1 || menu.data.get(0) != 0) return;
                capture(client, "monitor-current.png");
                click(client, menu, 238, 8);
                stage = 10;
                return;
            }
            if (stage == 10) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(2) != 0 || menu.data.get(1) != receipt.get("incidentCount").getAsInt() ||
                        menu.data.get(3) != 10) return;
                if (CASE.equals("privacy") && client.player.getUUID().toString().equals(
                        "0023ed57-716f-3ea0-9c42-9f2240aeac6e") &&
                        !MonitorHighlightClient.liveEdges().isEmpty())
                    throw new IllegalStateException("Beta received an Alpha highlight before requesting one");
                if (hoverFrames++ == 0) { MonitorDriverPlatform.hoverFirst(client, true); return; }
                if (hoverFrames < 9) return;
                capture(client, "monitor-latest.png");
                MonitorDriverPlatform.hoverFirst(client, false);
                if (!MonitorDriverPlatform.wheel(client)) throw new IllegalStateException("Wheel ignored");
                stage = 1;
                return;
            }
            if (stage == 1) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(0) != expectedOffset) return;
                if (expectedOffset == 1) {
                    capture(client, "monitor-scrolled.png");
                    expectedOffset = menu.data.get(1) - 10;
                    if (!MonitorDriverPlatform.dragToEnd(client)) throw new IllegalStateException("Drag ignored");
                    return;
                }
                capture(client, "monitor-oldest.png");
                click(client, menu, 45, 8);
                stage = 2;
                return;
            }
            if (stage == 2) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(2) != 1 || menu.data.get(0) != 0) return;
                capture(client, "monitor-active.png");
                click(client, menu, 146, 8);
                stage = 3;
                return;
            }
            if (stage == 3) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(2) != 2) return;
                capture(client, "monitor-resolved.png");
                int staleRow = CASE.startsWith("migration") ?
                        receipt.get("staleResolvedRow").getAsInt() : 2;
                if (staleRow < 0 || staleRow >= menu.data.get(3) ||
                        (menu.data.get(4 + staleRow * MonitorMenu.STRIDE + 3) & 2) == 0)
                    throw new IllegalStateException("Stale resolved provider row lost its saved hint");
                click(client, menu, 80, 42 + staleRow * 18);
                stage = 4;
                return;
            }
            if (stage == 4) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(MonitorMenu.UNAVAILABLE) == 0) return;
                capture(client, "monitor-unavailable.png");
                click(client, menu, CASE.startsWith("migration") ? 238 : 45, 8);
                stage = 5;
                return;
            }
            if (stage == 5) {
                if (!(client.screen instanceof MonitorScreen) ||
                        !(client.player.containerMenu instanceof MonitorMenu menu) ||
                        menu.data.get(2) != (CASE.startsWith("migration") ? 0 : 1) ||
                        menu.data.get(0) != 0 || menu.data.get(3) == 0) return;
                if (CASE.equals("privacy") && !client.player.getUUID().toString().equals(
                        "0023ed57-716f-3ea0-9c42-9f2240aeac6e")) {
                    var control = privacyControl();
                    if (!privacyRequested) {
                        Files.createDirectories(control);
                        Files.writeString(control.resolve("privacy-request-ready"),
                                client.player.getUUID().toString());
                        privacyRequested = true;
                    }
                    if (!Files.isRegularFile(control.resolve("privacy-fixture-ready"))) return;
                }
                click(client, menu, 80, 42);
                stage = 6;
                return;
            }
            if (stage == 6) {
                if (client.screen != null || MonitorHighlightClient.liveEdges().isEmpty()) return;
                client.player.setYRot(-30);
                client.player.setXRot(5);
                client.options.hideGui = true;
                if (++aimedFrames < 8) return;
                if (CASE.equals("privacy")) {
                    var boundary = SERVER_OUTPUT.resolve("monitor-privacy-boundary.json");
                    if (!Files.isRegularFile(boundary)) return;
                    var evidence = JsonParser.parseString(Files.readString(boundary)).getAsJsonObject();
                    if (!evidence.get("pass").getAsBoolean() ||
                            evidence.get("realRecipient").getAsInt() < 1 ||
                            evidence.get("fixtureRecipient").getAsInt() != 0)
                        throw new IllegalStateException("Privacy boundary receipt did not prove private delivery");
                }
                capture(client, "monitor-highlight.png");
                receivedHighlight = true;
                if (CASE.equals("guide") || CASE.startsWith("migration")) {
                    if (client.player.getInventory().getItem(1).isEmpty()) return;
                    client.options.hideGui = false;
                    MonitorDriverPlatform.selectGuide(client.player);
                    client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                    stage = 7;
                    return;
                }
                stage = 8;
                return;
            }
            if (stage == 7) {
                if (client.screen == null || !client.screen.getClass().getName().endsWith(".GuideScreen")) return;
                var probe = Class.forName("com.ctux.split.monitor.driver.MonitorDriverGuideProbe");
                var screenType = net.minecraft.client.gui.screens.Screen.class;
                boolean exists = (boolean) probe.getMethod("hasPage", screenType, String.class)
                        .invoke(null, client.screen, "monitor.md");
                if (!exists) throw new IllegalStateException("Monitor chapter absent in real Guide navigation");
                probe.getMethod("navigate", screenType, String.class).invoke(null, client.screen, "monitor.md");
                String current = (String) probe.getMethod("currentPage", screenType)
                        .invoke(null, client.screen);
                if (!"ae2craftingtime:monitor.md".equals(current))
                    throw new IllegalStateException("Monitor chapter navigation opened " + current);
                guideScreen = client.screen;
                chapterNavigated = true;
                stage = 71;
                return;
            }
            if (stage == 71) {
                var probe = Class.forName("com.ctux.split.monitor.driver.MonitorDriverGuideProbe");
                boolean search = (boolean) probe.getMethod("searchSupported").invoke(null);
                if (!guidePageCaptured) {
                    capture(client, "monitor-guide.png");
                    guidePageCaptured = true;
                    return;
                }
                if (CAPTURES.stream().anyMatch(future -> !future.isDone())) return;
                if (search) {
                    client.setScreen((Screen) probe.getMethod("search", Screen.class, String.class)
                            .invoke(null, guideScreen, null));
                    stage = 72;
                    return;
                }
                stage = 8;
                return;
            }
            if (stage == 72) {
                if (client.screen == null || !client.screen.getClass().getName().contains("Search"))
                    throw new IllegalStateException("Monitor Guide search screen did not open");
                String query = client.getLanguageManager().getSelected().equals("uk_ua") ?
                        "монітор" : "monitor";
                var fields = client.screen.children().stream().filter(EditBox.class::isInstance)
                        .map(EditBox.class::cast).toList();
                if (fields.size() != 1)
                    throw new IllegalStateException("Monitor Guide search has no unique query field");
                var field = fields.get(0);
                var probe = Class.forName("com.ctux.split.monitor.driver.MonitorDriverGuideProbe");
                if (!searchQueryEntered) {
                    if (stageFrames < 5) return;
                    if (!field.getValue().isEmpty())
                        throw new IllegalStateException("Monitor Guide search did not open empty");
                    boolean indexed = (boolean) probe.getMethod("monitorSearchVisible", Screen.class,
                            String.class).invoke(null, guideScreen, query);
                    if (!indexed && stageFrames < 100) return;
                    if (!indexed) throw new IllegalStateException("Monitor chapter absent from Guide search index");
                    field.setValue(query);
                    searchQueryEntered = true;
                    stageFrames = 0;
                    return;
                }
                if (!query.equals(field.getValue()))
                    throw new IllegalStateException("Monitor Guide search query was lost");
                if (stageFrames < 10) return;
                chapterSearchVisible = (boolean) probe.getMethod("monitorSearchVisible", Screen.class,
                        String.class).invoke(null, guideScreen, query);
                var resultsField = client.screen.getClass().getDeclaredField("searchResults");
                resultsField.setAccessible(true);
                int visibleResults = ((java.util.List<?>) resultsField.get(client.screen)).size();
                if ((!chapterSearchVisible || visibleResults == 0) && stageFrames < 100) return;
                if (!chapterSearchVisible || visibleResults == 0)
                    throw new IllegalStateException("Monitor chapter absent from rendered Guide search");
                capture(client, "monitor-guide-search.png");
                stage = 8;
                return;
            }
            if (stage == 8) {
                if (CAPTURES.stream().anyMatch(future -> !future.isDone())) return;
                CAPTURES.forEach(java.util.concurrent.CompletableFuture::join);
                finish(client, receipt);
            }
        } catch (Exception error) {
            fail(error.toString());
        }
    }

    private static Path privacyControl() {
        String property = System.getProperty("ae2craftingtime.test.control", "");
        if (property.isBlank()) throw new IllegalStateException("Privacy control directory is required");
        return Path.of(property);
    }

    private static void finish(Minecraft client, JsonObject receipt) throws Exception {
                var result = new JsonObject();
                result.addProperty("pass", true);
                result.addProperty("case", CASE);
                result.addProperty("player", client.player.getUUID().toString());
                result.addProperty("locale", client.getLanguageManager().getSelected());
                result.addProperty("latestCount", receipt.get("incidentCount").getAsInt());
                result.addProperty("oldestOffset", expectedOffset);
                result.addProperty("privateHighlightReceived", receivedHighlight);
                result.addProperty("chapterNavigated", chapterNavigated);
                result.addProperty("chapterSearchVisible", chapterSearchVisible);
                var shots = new com.google.gson.JsonArray();
                SHOTS.forEach(shots::add);
                result.add("screenshots", shots);
                Files.writeString(OUTPUT.resolve("monitor-client.json"), result.toString(), StandardCharsets.UTF_8);
                LOG.info("MONITOR_ENGINE CLIENT_PASS case={} player={}", CASE, client.player.getUUID());
                stopped = true;
                client.stop();
    }

    private static void click(Minecraft client, MonitorMenu menu, int x, int y) {
        if (!(client.screen instanceof MonitorScreen screen) ||
                !MonitorDriverPlatform.click(client,
                        (((net.minecraft.client.gui.screens.Screen) screen).width - 292) / 2 + x,
                        (((net.minecraft.client.gui.screens.Screen) screen).height - 230) / 2 + y))
            throw new IllegalStateException("Monitor button was not hit at " + x + "," + y);
    }

    private static void capture(Minecraft client, String name) throws Exception {
        Files.createDirectories(OUTPUT);
        CAPTURES.add(MonitorDriverPlatform.capture(client, OUTPUT.resolve(name)));
        SHOTS.add(name);
    }

    private static void fail(String reason) {
        stopped = true;
        LOG.error("MONITOR_ENGINE CLIENT_FAIL case={} stage={} {}", CASE, stage, reason);
        try {
            Files.createDirectories(OUTPUT);
            var result = new JsonObject();
            result.addProperty("pass", false);
            result.addProperty("case", CASE);
            result.addProperty("stage", stage);
            result.addProperty("failure", reason);
            var receipt = OUTPUT.resolve("monitor-client.json");
            Files.writeString(receipt, result.toString(), StandardCharsets.UTF_8);
            try (var channel = java.nio.channels.FileChannel.open(receipt,
                    java.nio.file.StandardOpenOption.WRITE)) { channel.force(true); }
        } catch (Exception error) { LOG.error("Could not write Monitor client failure", error); }
        var client = Minecraft.getInstance();
        try {
            var world = client.getSingleplayerServer() == null ? null :
                    client.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                            .toAbsolutePath().normalize();
            String name = System.getProperty("ae2craftingtime.test.world", "");
            if (world != null && name.matches("monitor-[a-f0-9]{12}") &&
                    world.getFileName().toString().equals(name) &&
                    Files.readString(world.resolve(".monitor-disposable")).trim().equals(name))
                Runtime.getRuntime().halt(74);
        } catch (Exception ignored) { }
        client.stop();
    }
}
