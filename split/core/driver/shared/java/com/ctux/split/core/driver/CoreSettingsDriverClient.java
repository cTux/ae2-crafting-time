package com.ctux.split.core.driver;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.split.core.client.CoreClientSettings;
import com.ctux.split.core.client.CoreConfigureScreen;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Isolated client fixture: opens the loader's real Configure factory and exercises widgets. */
public final class CoreSettingsDriverClient {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingcoredriver");
    private static String scenario;
    private static Path evidence;
    private static boolean modMenu;
    private static int phase;
    private static int phaseAt;
    private static int deadline;
    private static CompletableFuture<Void> screenshot;
    private static CoreSettingsWire.Message original;
    private static int initialOpacity;
    private static Map<String, String> beforeClient;
    private static Consumer<byte[]> realSender;
    private static long refreshSequence;
    private static Screen refreshScreen;
    private static Screen renderedScreen;
    private static int renderedFrames;
    private static Screen overlaysClearedScreen;
    private static int overlaysClearedAtFrames;

    static void rendered(Screen screen) {
        if (screen != Minecraft.getInstance().screen) return;
        if (renderedScreen != screen) {
            renderedScreen = screen;
            renderedFrames = 0;
        }
        renderedFrames++;
    }

    private static boolean screenReady(Minecraft client) {
        if (renderedScreen != client.screen || renderedFrames < 3) return false;
        if (overlaysClearedScreen != client.screen) {
            CoreSettingsDriverClientPlatform.clearOverlays(client);
            CoreSettingsDriverClientPlatform.parkPointer(client);
            overlaysClearedScreen = client.screen;
            overlaysClearedAtFrames = renderedFrames;
            return false;
        }
        return renderedFrames >= overlaysClearedAtFrames + 3;
    }

    public static void initialize() {
        scenario = System.getProperty("ae2ct.coreSettingsCase");
        if (scenario == null || scenario.isBlank()) return;
        if (!CoreSettingsDriverScenario.valid(scenario, scenario.equals("migration-first") ? "first"
                : scenario.equals("migration-repeat") ? "second" : "single"))
            throw new IllegalStateException("unknown Core settings client case");
        evidence = Path.of(System.getProperty("ae2ct.coreSettingsEvidence"));
        modMenu = Boolean.parseBoolean(System.getProperty("ae2ct.coreSettingsModMenu", "false"));
        if (scenario.equals("configure-contributor")) CoreClientSettings.registerContributor(
                new SplitSettingsRegistry.Entry("ae2craftingcoredriver:extra", "ae2craftingcoredriver:contributed",
                        SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.BOOLEAN,
                        "false", 1000, 0, 0));
        CoreSettingsDriverClientPlatform.register();
        LOG.info("CORE_SETTINGS CLIENT_READY case={} modmenu={}", scenario, modMenu);
    }

    static void tick() {
        if (scenario == null || phase == 99 || phase == -1) return;
        var client = Minecraft.getInstance();
        try {
            if (deadline == 0) deadline = 1800;
            if (--deadline <= 0) throw new IllegalStateException("settings client case timed out phase " + phase);
            if (phase == 0) {
                if (client.player == null || client.level == null || CoreClientSettings.snapshot() == null) return;
                if (!client.getLanguageManager().getSelected().equals(
                        System.getProperty("ae2ct.coreSettingsLanguage", "en_us")))
                    throw new IllegalStateException("settings screenshot language did not load");
                CoreSettingsDriverClientPlatform.maximize(client);
                original = CoreClientSettings.snapshot();
                if (scenario.equals("migration-first") || scenario.equals("migration-repeat")) {
                    initialOpacity = Integer.parseInt(CoreClientSettings.local().get("ae2craftingcore:badgeOpacity"));
                    if (initialOpacity != (scenario.equals("migration-first") ? 139 : 140)
                            || !Boolean.parseBoolean(CoreClientSettings.local().get("ae2craftingcore:badgeBackground")))
                        throw new IllegalStateException("M1 client settings migration or repeated edit was lost");
                }
                if (scenario.equals("configure-missing") &&
                        !Files.isRegularFile(client.gameDirectory.toPath().resolve("config/ae2craftingcoredriver-client.toml")))
                    throw new IllegalStateException("removed contributor file was not retained");
                var screen = CoreSettingsDriverClientPlatform.openConfigure(client, modMenu);
                if (!(screen instanceof CoreConfigureScreen))
                    throw new IllegalStateException("loader Configure did not open Core's native screen");
                client.setScreen(screen);
                phase = 1;
                phaseAt = 0;
                return;
            }
            if (phase == 1) {
                if (++phaseAt < 5 || !screenReady(client)) return;
                assertScreen(client);
                if (scenario.equals("configure-contributor") && categoryButtonCount(client.screen) != 2)
                    throw new IllegalStateException("contributor did not add a category tab");
                if (scenario.equals("configure-missing") && categoryButtonCount(client.screen) != 1)
                    throw new IllegalStateException("removed contributor still has a tab");
                screenshot = capture(client, "client");
                phase = 2;
                return;
            }
            if (phase == 2) {
                if (!screenshot.isDone()) return;
                screenshot.join();
                click(client.screen, buttons(client.screen).get(1)); // Server tab.
                phase = 3;
                phaseAt = 0;
                return;
            }
            if (phase == 3) {
                if (++phaseAt < 5 || !screenReady(client)) return;
                assertScreen(client);
                var buttons = buttons(client.screen);
                if (buttons.size() < 5) throw new IllegalStateException("Server groups missing");
                if (scenario.equals("nonoperator") && original.editable())
                    throw new IllegalStateException("nonoperator received editable snapshot");
                if (scenario.equals("operator") && !original.editable())
                    throw new IllegalStateException("operator received read-only snapshot");
                screenshot = capture(client, "server");
                phase = 4;
                return;
            }
            if (phase == 4) {
                if (!screenshot.isDone()) return;
                screenshot.join();
                act(client);
                return;
            }
            if (phase == 5) {
                var latest = CoreClientSettings.snapshot();
                if (latest == null || latest.requestId() != 810) return;
                if (latest.revision() != original.revision() + 1) throw new IllegalStateException("first update failed");
                var stale = new LinkedHashMap<>(original.values());
                stale.put("ae2craftingcore:maxSamples", "20");
                CoreClientSettings.update(original.revision(), 811, stale);
                phase = 6;
                return;
            }
            if (phase == 6) {
                var latest = CoreClientSettings.snapshot();
                if (latest == null || latest.requestId() != 811) return;
                if (latest.revision() != original.revision() + 1
                        || "20".equals(latest.values().get("ae2craftingcore:maxSamples")))
                    throw new IllegalStateException("stale update overwrote accepted value");
                pass("stale-rejected");
                return;
            }
            if (phase == 7) {
                var latest = CoreClientSettings.snapshot();
                if (latest == null || latest.requestId() != 812) return;
                if (latest.revision() != original.revision() || !latest.values().equals(original.values()))
                    throw new IllegalStateException("denied update changed settings");
                pass("permission-rejected");
                return;
            }
            if (phase == 8) {
                var latest = CoreClientSettings.snapshot();
                if (latest == null || latest.revision() <= original.revision()) return;
                if (latest.revision() != original.revision() + 1)
                    throw new IllegalStateException("operator UI save was not accepted");
                pass("authorized-save");
                return;
            }
            if (phase == 9) {
                if (++phaseAt < 210 || !screenReady(client)) return;
                var screen = client.screen;
                if (!(screen instanceof CoreConfigureScreen)) throw new IllegalStateException("timeout screen closed");
                screenshot = capture(client, "timeout");
                phase = 10;
                return;
            }
            if (phase == 10) {
                if (!screenshot.isDone()) return;
                screenshot.join();
                restoreSender();
                var timeoutStatus = Component.translatable("config.ae2craftingcore.timeout_client_saved").getString();
                if (buttons(client.screen).stream().noneMatch(button -> button.getMessage().getString().equals(timeoutStatus)))
                    throw new IllegalStateException("timeout lacks explicit partial-save status");
                refreshSequence = CoreClientSettings.snapshotSequence();
                refreshScreen = client.screen;
                var refresh = footerDone(client.screen);
                if (!refresh.getMessage().getString().equals(Component.translatable("config.ae2craftingcore.refresh").getString()))
                    throw new IllegalStateException("timeout lacks refresh action");
                click(client.screen, refresh);
                if (client.screen != refreshScreen) throw new IllegalStateException("refresh reused an old snapshot");
                phase = 19;
            }
            if (phase == 19) {
                if (CoreClientSettings.snapshotSequence() <= refreshSequence || client.screen == refreshScreen) return;
                if (!(client.screen instanceof CoreConfigureScreen))
                    throw new IllegalStateException("refresh did not reopen Configure");
                pass("simulated-timeout-client-saved-and-fresh-refresh");
            }
            if (phase == 11) {
                if (client.getConnection() != null) return;
                var screen = CoreClientSettings.configure(null);
                client.setScreen(screen);
                if (CoreClientSettings.snapshot() != null) throw new IllegalStateException("snapshot leaked after disconnect");
                phaseAt = 0;
                phase = 12;
            }
            if (phase == 12) {
                if (++phaseAt < 5) return;
                click(client.screen, buttons(client.screen).get(1));
                phaseAt = 0;
                phase = 14;
            }
            if (phase == 14) {
                if (++phaseAt < 5 || !screenReady(client)) return;
                screenshot = capture(client, "no-server");
                phase = 13;
            }
            if (phase == 13) {
                if (!screenshot.isDone()) return;
                screenshot.join();
                pass("no-server-unavailable");
            }
            if (phase == 15) {
                var latest = CoreClientSettings.snapshot();
                if (latest == null || latest.requestId() != 814) return;
                if (latest.revision() != original.revision()
                        || !latest.values().equals(original.values()))
                    throw new IllegalStateException("invalid update changed server values");
                pass("invalid-value-rejected");
            }
            if (phase == 16) {
                if (++phaseAt < 60) return;
                client.getConnection().getConnection().disconnect(Component.literal("Core settings no-server driver"));
                phase = 11;
            }
            if (phase == 17) {
                if (!screenshot.isDone()) return;
                screenshot.join();
                click(client.screen, buttons(client.screen).get(0));
                click(client.screen, rowButton(client.screen, 0));
                firstInput(client.screen).setValue("141");
                click(client.screen, buttons(client.screen).get(1));
                click(client.screen, buttons(client.screen).get(0));
                if (!"141".equals(firstInput(client.screen).getValue()))
                    throw new IllegalStateException("numeric draft lost across tabs");
                firstInput(client.screen).setValue("999");
                var invalid = client.screen;
                click(client.screen, buttons(client.screen).get(1));
                if (client.screen != invalid) throw new IllegalStateException("invalid opacity accepted");
                named(client.screen, "config.ae2craftingcore.invalid");
                click(client.screen, named(client.screen, "config.ae2craftingcore.reset_group"));
                if (!"176".equals(firstInput(client.screen).getValue()))
                    throw new IllegalStateException("group reset did not restore opacity");
                click(client.screen, named(client.screen, "gui.cancel"));
                if (!beforeClient.equals(CoreClientSettings.local()))
                    throw new IllegalStateException("group reset or Cancel persisted the draft");
                pass("scroll-input-group-reset-cancel");
            }
            if (phase == 18) {
                if (++phaseAt < 5 || !screenReady(client)) return;
                assertScreen(client);
                screenshot = capture(client, "server-scrolled");
                phase = 17;
            }
        } catch (Throwable error) {
            phase = -1;
            restoreSender();
            LOG.error("CORE_SETTINGS CLIENT_FAIL case={} phase={}", scenario, phase, error);
        }
    }

    private static void act(Minecraft client) throws Exception {
        switch (scenario) {
            case "migration-first" -> {
                var edited = new LinkedHashMap<>(CoreClientSettings.local());
                edited.put("ae2craftingcore:badgeOpacity", "140");
                CoreClientSettings.saveLocal(edited);
                pass("first-import-and-client-edit");
            }
            case "migration-repeat" -> pass("edit-survived-second-import");
            case "configure-contributor" -> {
                click(client.screen, buttons(client.screen).get(0));
                var next = named(client.screen, "config.ae2craftingcoredriver.group.contributed");
                click(client.screen, next);
                var row = rowButton(client.screen, 0);
                click(client.screen, row);
                click(client.screen, buttons(client.screen).get(buttons(client.screen).size() - 1));
                if (!"true".equals(CoreClientSettings.local().get("ae2craftingcoredriver:extra")))
                    throw new IllegalStateException("contributor save failed");
                var path = client.gameDirectory.toPath().resolve("config/ae2craftingcoredriver-client.toml");
                var loaded = com.ctux.ae2craftingtime.core.SplitSettingsStore.load(path,
                        client.gameDirectory.toPath().resolve("config/ae2craftingtime-client.toml"),
                        client.gameDirectory.toPath().resolve("config/ae2craftingtime-common.toml"),
                        "ae2craftingcoredriver", SplitSettingsRegistry.Scope.CLIENT, CoreSettingsValues.REGISTRY);
                if (!"true".equals(loaded.values().get("ae2craftingcoredriver:extra")))
                    throw new IllegalStateException("contributor edit was not persisted");
                pass("contributed-tab-and-persisted-save");
            }
            case "configure-base" -> {
                beforeClient = Map.copyOf(CoreClientSettings.local());
                click(client.screen, named(client.screen, "config.ae2craftingcore.group.diagnostics"));
                var first = rowButton(client.screen, 0);
                int x = first.getX() + 5, y = first.getY() + 5;
                if (!CoreSettingsDriverClientPlatform.wheel(client.screen, x, y, -1)
                        || first.getMessage().equals(rowButton(client.screen, 0).getMessage()))
                    throw new IllegalStateException("wheel did not move diagnostics");
                CoreSettingsDriverClientPlatform.wheel(client.screen, x, y, 1);
                int track = first.getX() + first.getWidth() + 6;
                CoreSettingsDriverClientPlatform.drag(client.screen, track, y, footerDone(client.screen).getY());
                var last = rowButton(client.screen, 0).getMessage();
                if (first.getMessage().equals(last)) throw new IllegalStateException("thumb did not move");
                click(client.screen, buttons(client.screen).get(0));
                click(client.screen, buttons(client.screen).get(1));
                if (!last.equals(rowButton(client.screen, 0).getMessage()))
                    throw new IllegalStateException("scroll position lost across scopes");
                phaseAt = 0;
                phase = 18;
            }
            case "configure-missing" -> pass("removed-contributor-hidden-and-file-retained");
            case "operator" -> {
                var row = rowButton(client.screen, 1);
                click(client.screen, row);
                click(client.screen, buttons(client.screen).get(buttons(client.screen).size() - 1));
                phase = 8;
            }
            case "nonoperator" -> {
                var row = rowButton(client.screen, 0);
                if (row.active) throw new IllegalStateException("nonoperator toggle active");
                var attempted = new LinkedHashMap<>(original.values());
                attempted.put("ae2craftingcore:maxSamples", "20");
                CoreClientSettings.update(original.revision(), 812, attempted);
                phase = 7;
            }
            case "stale" -> {
                var first = new LinkedHashMap<>(original.values());
                first.put("ae2craftingcore:maxSamples", "19");
                CoreClientSettings.update(original.revision(), 810, first);
                phase = 5;
            }
            case "rejected" -> {
                var values = new LinkedHashMap<>(original.values());
                values.put("ae2craftingcore:maxSamples", "101");
                var malformed = CoreSettingsWire.encode(new CoreSettingsWire.Message(
                        CoreSettingsWire.Action.UPDATE, original.revision(), false, 814, values));
                CoreSettingsDriverClientPlatform.sendRaw(malformed);
                phase = 15;
            }
            case "timeout" -> {
                var field = CoreClientSettings.class.getDeclaredField("sender");
                field.setAccessible(true);
                @SuppressWarnings("unchecked") var saved = (Consumer<byte[]>) field.get(null);
                realSender = saved;
                field.set(null, (Consumer<byte[]>) bytes -> { });
                var row = rowButton(client.screen, 1);
                click(client.screen, row);
                click(client.screen, buttons(client.screen).get(buttons(client.screen).size() - 1));
                int footer = footerDone(client.screen).getY();
                if (buttons(client.screen).stream().anyMatch(button -> button.getY() == footer
                        && button.active && !button.getMessage().getString().equals(Component.translatable("gui.cancel").getString())))
                    throw new IllegalStateException("pending save leaves a mutation or save button active");
                phaseAt = 0;
                phase = 9;
            }
            case "no-server" -> {
                phaseAt = 0;
                phase = 16;
            }
            default -> throw new IllegalStateException("Unhandled Core settings case " + scenario);
        }
    }

    private static EditBox firstInput(Screen screen) {
        return screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().orElseThrow(() -> new IllegalStateException("appearance lacks numeric input"));
    }
    private static Button named(Screen screen, String key) {
        String label = Component.translatable(key).getString();
        return buttons(screen).stream().filter(b -> b.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing button " + key));
    }
    private static Button footerDone(Screen screen) {
        var controls = buttons(screen);
        return controls.stream().max(java.util.Comparator.comparingInt(Button::getY)
                .thenComparingInt(Button::getX)).orElseThrow();
    }
    private static int categoryButtonCount(Screen screen) {
        var controls = buttons(screen);
        var first = controls.get(0);
        int footer = footerDone(screen).getY();
        return (int) controls.stream().filter(b -> b.getX() == first.getX()
                && b.getY() > first.getY() && b.getY() < footer - 16).count();
    }
    private static Button rowButton(Screen screen, int index) {
        var controls = buttons(screen);
        var first = controls.get(0);
        int footer = footerDone(screen).getY();
        return controls.stream().filter(b -> b.getX() > first.getX()
                && b.getY() > first.getY() && b.getY() < footer - 16).skip(index).findFirst().orElseThrow();
    }

    private static void assertScreen(Minecraft client) {
        if (!(client.screen instanceof CoreConfigureScreen screen))
            throw new IllegalStateException("Configure screen disappeared");
        if (((Screen) screen).getTitle().getString().startsWith("config."))
            throw new IllegalStateException("Configure title lacks translation");
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        for (var widget : ((Screen) screen).children()) if (widget instanceof AbstractWidget item &&
                (item.getX() < 0 || item.getY() < 0 || item.getX() + item.getWidth() > width
                        || item.getY() + item.getHeight() > height))
            throw new IllegalStateException("Configure widget clips the viewport: " + item.getMessage());
    }

    private static java.util.List<Button> buttons(Screen screen) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }
    private static void click(Screen screen, Button button) {
        double x = button.getX() + button.getWidth() / 2.0;
        double y = button.getY() + button.getHeight() / 2.0;
        if (!CoreSettingsDriverClientPlatform.click(screen, x, y))
            throw new IllegalStateException("Configure hit target missed");
    }
    private static CompletableFuture<Void> capture(Minecraft client, String name) throws Exception {
        Files.createDirectories(evidence);
        var path = evidence.resolve(scenario + "-" + name + ".png");
        return CoreSettingsDriverClientPlatform.capture(client, path);
    }
    private static void restoreSender() {
        if (realSender == null) return;
        try {
            Field field = CoreClientSettings.class.getDeclaredField("sender");
            field.setAccessible(true);
            field.set(null, realSender);
            realSender = null;
        } catch (ReflectiveOperationException error) { LOG.error("Could not restore Core sender", error); }
    }
    private static void pass(String detail) {
        phase = 99;
        LOG.info("CORE_SETTINGS CLIENT_PASS case={} detail={} revision={} opacity={} modmenu={}",
                scenario, detail, CoreClientSettings.snapshot() == null ? -1 : CoreClientSettings.snapshot().revision(),
                CoreClientSettings.local().get("ae2craftingcore:badgeOpacity"), modMenu);
    }
    private CoreSettingsDriverClient() { }
}
