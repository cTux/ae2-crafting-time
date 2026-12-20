package com.ctux.split.guide.driver;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.InteractionHand;
import org.slf4j.LoggerFactory;

/** Uses the saved stack through the real item interaction, with no Guide linkage. */
public final class GuideDriverClient {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingguidedriver");
    private static final boolean ACTIVE = "guide-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static final String PHASE = System.getProperty("ae2craftingtime.test.guidePhase", "");
    private static final Path OUTPUT = ACTIVE ?
            Path.of(System.getProperty("ae2craftingtime.test.output")) : null;
    private static int ticks;
    private static int step;
    private static int stepTicks;
    private static java.util.concurrent.CompletableFuture<Void> capture;
    private static net.minecraft.client.gui.screens.Screen guideScreen;
    private static final java.util.List<String> SCREENSHOTS = new java.util.ArrayList<>();
    private static final java.util.List<String> VISITED = new java.util.ArrayList<>();
    private static boolean ordinaryBookVerified;
    private static boolean linkClickVerified;
    private static boolean searchQueryEntered;

    private GuideDriverClient() { }

    public static void initialize() {
        if (ACTIVE) {
            GuideDriverClientPlatform.register();
            LOG.info("GUIDE_ENGINE CLIENT_READY phase={}", PHASE);
        }
    }

    public static void tick() {
        if (!ACTIVE || step == 99 || step == -1) return;
        var client = Minecraft.getInstance();
        if (++ticks > 1800) { fail("client timeout at step " + step); return; }
        try {
            if (client.player == null || client.level == null) return;
            var receiptPath = OUTPUT.resolve("guide-result.json");
            if (!Files.isRegularFile(receiptPath)) return;
            var server = JsonParser.parseString(Files.readString(receiptPath)).getAsJsonObject();
            if (!PHASE.equals(server.get("phase").getAsString()))
                throw new IllegalStateException("Server receipt belongs to another Guide phase");
            if (!server.get("pass").getAsBoolean() || !server.get("safeToSave").getAsBoolean())
                throw new IllegalStateException("server refused preservation; do not save world");
            String expectedLocale = System.getProperty("ae2craftingtime.test.guideLocale", "");
            String locale = client.getLanguageManager().getSelected();
            if (!expectedLocale.isEmpty() && !expectedLocale.equals(locale))
                throw new IllegalStateException("Wrong client locale " + locale);
            if (step == 0) {
                var stack = client.player.getInventory().getItem(1);
                if (stack.isEmpty()) return;
                if (stack.getCount() != 1 ||
                        !GuideDriverClientPlatform.itemId(stack).equals(
                                server.get("bookItemId").getAsString()))
                    throw new IllegalStateException("Client did not receive saved guide stack");
                if (GuideDriverModState.fabric()) {
                    var ordinary = client.player.getInventory().getItem(2);
                    if (ordinary.isEmpty()) return;
                    if (!GuideDriverClientPlatform.itemId(ordinary).equals("minecraft:book") ||
                            !server.get("ordinaryBookControl").getAsBoolean())
                        throw new IllegalStateException("Fabric ordinary book control did not sync");
                    GuideDriverClientPlatform.selectOrdinaryBook(client.player);
                    client.setScreen(null);
                    client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                    step = 40;
                    stepTicks = 0;
                    return;
                }
                GuideDriverClientPlatform.selectBook(client.player);
                if (PHASE.startsWith("removed")) {
                    client.setScreen(null);
                    step = 20;
                    stepTicks = 0;
                    return;
                }
                if (!GuideDriverModState.loaded("ae2craftingguide"))
                    throw new IllegalStateException("Guide should be installed");
                client.setScreen(null);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                step = 1;
                ticks = 0;
                return;
            }
            if (step == 40) {
                if (++stepTicks < 12) return;
                if (client.screen != null)
                    throw new IllegalStateException("Unmarked Fabric book opened " +
                            client.screen.getClass().getName());
                ordinaryBookVerified = true;
                GuideDriverClientPlatform.selectBook(client.player);
                if (PHASE.startsWith("removed")) {
                    step = 20;
                    stepTicks = 0;
                } else {
                    client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                    step = 1;
                    ticks = 0;
                }
                return;
            }
            if (step == 1) {
                if (client.screen == null) return;
                String screen = client.screen.getClass().getName();
                if (!screen.endsWith(".GuideScreen"))
                    throw new IllegalStateException("Book opened unrelated screen " + screen);
                if (ticks < 15) return;
                guideScreen = client.screen;
                // Opening may restore the previous chapter after a clean restart.
                navNavigate("index.md");
                step = 41;
                stepTicks = 0;
                return;
            }
            if (step == 41) {
                if (++stepTicks < 8) return;
                verifyPage("index.md");
                capture = GuideDriverClientPlatform.capture(client,
                        OUTPUT.resolve("guide-index.png"));
                SCREENSHOTS.add("guide-index.png");
                step = 2;
                return;
            }
            if (step == 2) {
                if (!capture.isDone()) return;
                capture.join();
                boolean time = GuideDriverModState.loaded("ae2craftingtime");
                if (!navHasPage("core-collection.md") ||
                        !navHasPage("core-configure.md") ||
                        !navHasPage("book-recipe.md") ||
                        navHasPage("getting-started.md") != time ||
                        navHasPage("features/index.md") != time ||
                        navHasPage("statuses/index.md") != time)
                    throw new IllegalStateException("Guide capability page set disagrees with installed Time");
                if (GuideDriverModState.fabric()) {
                    linkClickVerified = (boolean) navigation().getMethod("clickCollectionLink",
                            net.minecraft.client.gui.screens.Screen.class).invoke(null, guideScreen);
                    if (!linkClickVerified)
                        throw new IllegalStateException("Fabric index collection link was not clickable");
                } else navNavigate("core-collection.md");
                step = 3;
                stepTicks = 0;
                return;
            }
            if (step == 3) {
                if (++stepTicks < 8) return;
                verifyPage("core-collection.md");
                capture = GuideDriverClientPlatform.capture(client, OUTPUT.resolve("guide-collection.png"));
                SCREENSHOTS.add("guide-collection.png");
                step = 4;
                return;
            }
            if (step == 4) {
                if (!capture.isDone()) return;
                capture.join();
                navNavigate("core-configure.md");
                step = 5;
                stepTicks = 0;
                return;
            }
            if (step == 5) {
                if (++stepTicks < 8) return;
                verifyPage("core-configure.md");
                capture = GuideDriverClientPlatform.capture(client, OUTPUT.resolve("guide-configure.png"));
                SCREENSHOTS.add("guide-configure.png");
                step = 6;
                return;
            }
            if (step == 6) {
                if (!capture.isDone()) return;
                capture.join();
                navNavigate("book-recipe.md");
                step = 7;
                stepTicks = 0;
                return;
            }
            if (step == 7) {
                if (++stepTicks < 8) return;
                verifyPage("book-recipe.md");
                capture = GuideDriverClientPlatform.capture(client, OUTPUT.resolve("guide-recipe.png"));
                SCREENSHOTS.add("guide-recipe.png");
                step = 8;
                return;
            }
            if (step == 8) {
                if (!capture.isDone()) return;
                capture.join();
                if (GuideDriverModState.loaded("ae2craftingtime")) {
                    navNavigate("features/index.md");
                    step = 9;
                    stepTicks = 0;
                } else {
                    step = 11;
                    stepTicks = 0;
                }
                return;
            }
            if (step == 9) {
                if (++stepTicks < 8) return;
                verifyPage("features/index.md");
                capture = GuideDriverClientPlatform.capture(client, OUTPUT.resolve("guide-time.png"));
                SCREENSHOTS.add("guide-time.png");
                step = 10;
                return;
            }
            if (step == 10) {
                if (!capture.isDone()) return;
                capture.join();
                step = 11;
                stepTicks = 0;
            }
            if (step == 11) {
                if (navSearchSupported()) {
                    client.setScreen(navSearch(null));
                    step = 12;
                    stepTicks = 0;
                } else step = 30;
                return;
            }
            if (step == 12) {
                if (client.screen == null || !client.screen.getClass().getName().contains("Search"))
                    throw new IllegalStateException("Guide search screen did not open");
                String query = locale.equals("uk_ua") ? "Призупинення" : "suspension";
                var fields = client.screen.children().stream().filter(EditBox.class::isInstance)
                        .map(EditBox.class::cast).toList();
                if (fields.size() != 1)
                    throw new IllegalStateException("Guide search screen has no unique query field");
                var field = fields.get(0);
                boolean expected = GuideDriverModState.loaded("ae2craftingtime");
                if (!searchQueryEntered) {
                    if (++stepTicks < 5) return;
                    if (!field.getValue().isEmpty())
                        throw new IllegalStateException("Guide search did not open with an empty query");
                    // GuideME indexes asynchronously. Enter only after its own search API can see
                    // the chapter, so the EditBox responder builds the rendered result list.
                    if (expected && !navTimeSearchVisible(query)) {
                        if (stepTicks < 100) return;
                        throw new IllegalStateException("Guide search did not index the Time chapter");
                    }
                    field.setValue(query);
                    searchQueryEntered = true;
                    stepTicks = 0;
                    return;
                }
                if (!query.equals(field.getValue()))
                    throw new IllegalStateException("Guide search query was lost after entry");
                if (++stepTicks < 10) return;
                if (navTimeSearchVisible(query) != expected) {
                    if (expected && stepTicks < 100) return;
                    throw new IllegalStateException("Guide search leaked or omitted Time chapter");
                }
                var resultsField = client.screen.getClass().getDeclaredField("searchResults");
                resultsField.setAccessible(true);
                int visibleResults = ((java.util.List<?>) resultsField.get(client.screen)).size();
                if ((visibleResults > 0) != expected) {
                    if (expected && stepTicks < 100) return;
                    throw new IllegalStateException("Guide rendered search results disagree with installed Time: " +
                            visibleResults);
                }
                capture = GuideDriverClientPlatform.capture(client, OUTPUT.resolve("guide-search.png"));
                SCREENSHOTS.add("guide-search.png");
                step = 30;
                return;
            }
            if (step == 20) {
                if (++stepTicks < 8) return;
                capture = GuideDriverClientPlatform.capture(client,
                        OUTPUT.resolve("guide-removed.png"));
                SCREENSHOTS.add("guide-removed.png");
                step = 30;
                return;
            }
            if (step == 30) {
                if (capture != null && !capture.isDone()) return;
                if (capture != null) capture.join();
                var result = new JsonObject();
                result.addProperty("phase", PHASE);
                result.addProperty("pass", true);
                result.addProperty("locale", locale);
                result.addProperty("opened", guideScreen != null);
                result.addProperty("screen", client.screen == null ? "" : client.screen.getClass().getName());
                var shots = new com.google.gson.JsonArray();
                SCREENSHOTS.forEach(shots::add);
                result.add("screenshots", shots);
                result.addProperty("searchSupported", guideScreen != null && navSearchSupported());
                result.addProperty("navigationVerified", guideScreen != null);
                result.addProperty("ordinaryBookVerified", ordinaryBookVerified);
                result.addProperty("linkClickVerified", linkClickVerified);
                var visited = new com.google.gson.JsonArray();
                VISITED.forEach(visited::add);
                result.add("visitedPages", visited);
                result.addProperty("jeiPresent", GuideDriverModState.loaded("jei"));
                boolean discovery = false;
                if (guideScreen != null && GuideDriverModState.loaded("jei") &&
                        GuideDriverClientPlatform.jeiDiscoveryExpected()) {
                    var probe = Class.forName("com.ctux.split.guide.GuideDiscoveryProbe");
                    discovery = (boolean) probe.getMethod("observed").invoke(null);
                    if (!discovery) throw new IllegalStateException("JEI guide discovery callbacks not observed");
                }
                result.addProperty("jeiDiscoveryObserved", discovery);
                Files.writeString(OUTPUT.resolve("guide-client.json"), result.toString(), StandardCharsets.UTF_8);
                step = 99;
                LOG.info("GUIDE_ENGINE CLIENT_PASS phase={} locale={} screen={}",
                        PHASE, locale, result.get("screen").getAsString());
                client.stop();
            }
        } catch (Exception error) {
            fail(error.toString());
        }
    }

    private static void fail(String reason) {
        step = -1;
        LOG.error("GUIDE_ENGINE CLIENT_FAIL phase={} {}", PHASE, reason);
        try {
            Files.createDirectories(OUTPUT);
            var result = new JsonObject();
            result.addProperty("phase", PHASE);
            result.addProperty("pass", false);
            result.addProperty("failure", reason);
            Files.writeString(OUTPUT.resolve("guide-client.json"), result.toString(), StandardCharsets.UTF_8);
        } catch (Exception error) { LOG.error("Could not write Guide client failure", error); }
    }

    private static Class<?> navigation() throws ClassNotFoundException {
        return Class.forName("com.ctux.split.guide.driver.GuideDriverNavigation");
    }

    private static boolean navHasPage(String path) throws Exception {
        return (boolean) navigation().getMethod("hasPage",
                net.minecraft.client.gui.screens.Screen.class, String.class)
                .invoke(null, guideScreen, path);
    }

    private static void navNavigate(String path) throws Exception {
        navigation().getMethod("navigate",
                net.minecraft.client.gui.screens.Screen.class, String.class)
                .invoke(null, guideScreen, path);
    }

    private static void verifyPage(String path) throws Exception {
        String actual = (String) navigation().getMethod("currentPage",
                net.minecraft.client.gui.screens.Screen.class).invoke(null, guideScreen);
        String expected = "ae2craftingtime:" + path;
        if (!expected.equals(actual))
            throw new IllegalStateException("Guide link resolved " + actual + " rather than " + expected);
        VISITED.add(actual);
    }

    private static boolean navSearchSupported() throws Exception {
        return (boolean) navigation().getMethod("searchSupported").invoke(null);
    }

    private static boolean navTimeSearchVisible(String query) throws Exception {
        return (boolean) navigation().getMethod("timeSearchVisible",
                net.minecraft.client.gui.screens.Screen.class, String.class)
                .invoke(null, guideScreen, query);
    }

    private static net.minecraft.client.gui.screens.Screen navSearch(String query) throws Exception {
        return (net.minecraft.client.gui.screens.Screen) navigation().getMethod("search",
                net.minecraft.client.gui.screens.Screen.class, String.class)
                .invoke(null, guideScreen, query);
    }
}
