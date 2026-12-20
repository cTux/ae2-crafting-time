package com.ctux.split.debug.driver;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.split.core.client.CoreClientSettings;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Connected client witness; all gameplay requests use installed production modules. */
public final class DebugDriverClient {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingdebugdriver");
    private static final boolean ACTIVE = "debug-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static final String CASE = System.getProperty("ae2craftingdebug.test.case", "");
    private static final Set<String> CASES = Set.of("debug", "full", "removed", "client", "server",
            "rotate", "failed", "core");
    private static int ticks;
    private static int connectedTicks;
    private static boolean timeScreen;
    private static boolean monitorScreen;
    private static boolean monitorPacket;
    private static boolean timeAcknowledged;
    private static boolean monitorAcknowledged;
    private static boolean monitorScreenAcknowledged;
    private static boolean controlSent;
    private static String heldToken;
    private static net.minecraft.core.BlockPos expectedProvider;
    private static String expectedDimension;
    private static boolean receipt;
    private static boolean stopped;
    private static Object connection;
    private static int rotateRequests;
    private static boolean guideFailureProbed;

    private DebugDriverClient() { }
    public static void initialize() { if (ACTIVE) DebugDriverClientPlatform.register(); }

    public static void tick() {
        if (!ACTIVE || stopped) return;
        var client = Minecraft.getInstance();
        try {
            if (++ticks > 3600) throw new IllegalStateException("Debug client deadline exceeded");
            if (!CASES.contains(CASE)) throw new IllegalStateException("Unrecognized Debug case");
            var current = client.getConnection();
            if (current == null || client.player == null || !CoreClientSettings.connected()) return;
            if (connection != current) {
                if (heldToken != null)
                    throw new IllegalStateException("Debug held-job client connection changed");
                connection = current; connectedTicks = 0;
            }
            connectedTicks++;
            boolean expectedClient = !Set.of("removed", "server", "core", "failed").contains(CASE);
            boolean installedClient = !Set.of("removed", "server", "core").contains(CASE);
            if (DebugDriverPlatform.loaded("ae2craftingdebug") != installedClient)
                throw new IllegalStateException("Client Debug mod graph differs from case");
            if (expectedClient && !DebugHub.enabled(DebugEvent.Side.CLIENT) && connectedTicks < 100) return;
            if (DebugHub.enabled(DebugEvent.Side.CLIENT) != expectedClient)
                throw new IllegalStateException("Client Debug installation differs from case");
            if (CASE.equals("rotate") && rotateRequests < 64 && connectedTicks % 3 == 0) {
                CoreClientSettings.request();
                rotateRequests++;
            }
            boolean optional = !CASE.equals("core") && !CASE.equals("debug");
            boolean graphOptional = DebugDriverPlatform.loaded("ae2craftingtime") &&
                    DebugDriverPlatform.loaded("ae2issuesmonitor") &&
                    DebugDriverPlatform.loaded("ae2craftingguide");
            if (graphOptional != optional)
                throw new IllegalStateException("Client optional feature graph differs from case");
            if (optional) {
                if (heldToken == null) heldToken = held();
                if (heldToken == null) return;
                var seen = DebugDriverOptionalClient.tick(client, connectedTicks,
                        expectedProvider, expectedDimension);
                timeScreen |= seen.time();
                monitorScreen |= seen.monitor();
                monitorPacket |= seen.packet();
                if (!timeAcknowledged && timeScreen &&
                        com.ctux.ae2craftingtime.mc1201.ClientStats.CACHE.get(
                                new com.ctux.ae2craftingtime.core.ProfileKey("minecraft:smooth_stone")).isPresent()) {
                    if (!bothDebug() || (heldToken.equals(DebugHub.lastConsumedToken()) &&
                            DebugHub.observed(DebugEvent.Side.CLIENT, heldToken,
                                    DebugEvent.Kind.REPLY_RECEIVED) &&
                            DebugHub.observed(DebugEvent.Side.CLIENT, heldToken,
                                    DebugEvent.Kind.DISPLAY))) {
                        acknowledgement("debug-time-ack.json", bothDebug() ? heldToken : "");
                        timeAcknowledged = true;
                    }
                }
                if (timeAcknowledged && !controlSent && timeScreen) {
                    controlSent = com.ctux.ae2craftingtime.mc1201.ProviderLocateClick
                            .requestLocate("minecraft:smooth_stone");
                }
                if (timeAcknowledged && monitorScreen && !monitorScreenAcknowledged) {
                    acknowledgement("debug-monitor-screen.json", bothDebug() ? heldToken : "");
                    monitorScreenAcknowledged = true;
                }
                if (monitorScreenAcknowledged && !monitorAcknowledged && monitorPacket) {
                    acknowledgement("debug-monitor-ack.json", bothDebug() ? heldToken : "");
                    monitorAcknowledged = true;
                }
                if (!guideFailureProbed && CASE.equals("full")) {
                    guideFailureProbed = DebugDriverOptionalGuide.missingLoadedChapter();
                    if (!guideFailureProbed)
                        throw new IllegalStateException("Guide missing-loaded-chapter contract did not reject");
                }
            }
            if (!receipt && connectedTicks > (CASE.equals("rotate") ? 240 : 100) &&
                    (!CASE.equals("rotate") || rotateRequests == 64) &&
                    (!optional || (timeAcknowledged && controlSent && monitorAcknowledged)) &&
                    (!bothDebug() || heldToken.equals(DebugHub.lastConsumedToken()))) {
                receipt = true;
                write("PASS", "");
                LOG.info("DEBUG_DRIVER CLIENT_PASS case={} time={} correlation={} monitor={}", CASE,
                        timeScreen, DebugHub.consumedContexts(), monitorScreen);
            }
            if (receipt) {
                var control = Path.of(System.getProperty("ae2craftingtime.test.control", ""));
                var world = System.getProperty("ae2craftingtime.test.world", "");
                if (control.isAbsolute() && world.matches("debug-[a-f0-9]{12}") &&
                        Files.isRegularFile(control.resolve("debug-finish")) &&
                        world.equals(Files.readString(control.resolve("debug-finish"), StandardCharsets.US_ASCII).trim())) {
                    stopped = true;
                    client.stop();
                }
            }
        } catch (Exception error) {
            stopped = true;
            write("FAIL", error.getClass().getSimpleName());
            LOG.error("DEBUG_DRIVER CLIENT_FAIL", error);
            client.stop();
        }
    }

    private static boolean bothDebug() { return CASE.equals("full") || CASE.equals("rotate"); }

    private static Path control() {
        var directory = Path.of(System.getProperty("ae2craftingtime.test.control", ""));
        if (!directory.isAbsolute() ||
                !System.getProperty("ae2craftingtime.test.world", "").matches("debug-[a-f0-9]{12}"))
            throw new IllegalStateException("Debug client control identity is invalid");
        return directory;
    }

    private static String held() {
        var path = control().resolve("debug-held.json");
        if (!Files.isRegularFile(path)) return null;
        try {
            var data = com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if (!System.getProperty("ae2craftingtime.test.world").equals(data.get("world").getAsString()))
                return null;
            String token = data.get("token").getAsString();
            expectedProvider = new net.minecraft.core.BlockPos(data.get("providerX").getAsInt(),
                    data.get("providerY").getAsInt(), data.get("providerZ").getAsInt());
            expectedDimension = data.get("dimension").getAsString();
            if (!expectedDimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return null;
            return bothDebug() && !token.matches("[a-f0-9]{32}") ? null : token;
        } catch (Exception incomplete) { return null; }
    }

    private static void acknowledgement(String name, String token) {
        try {
            var directory = control();
            Files.createDirectories(directory);
            var value = new Gson().toJson(Map.of("world",
                    System.getProperty("ae2craftingtime.test.world"), "token", token));
            var temporary = directory.resolve(name + ".tmp");
            Files.writeString(temporary, value, StandardCharsets.UTF_8);
            Files.move(temporary, directory.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException error) { throw new IllegalStateException("Debug client acknowledgement failed", error); }
    }

    private static void write(String result, String failure) {
        try {
            var output = Path.of(System.getProperty("ae2craftingtime.test.output", ""));
            if (!output.isAbsolute()) return;
            Files.createDirectories(output);
            Files.writeString(output.resolve("debug-client.json"), new Gson().toJson(Map.ofEntries(
                    Map.entry("result", result), Map.entry("case", CASE),
                    Map.entry("world", System.getProperty("ae2craftingtime.test.world", "")),
                    Map.entry("clientDebug", DebugHub.enabled(DebugEvent.Side.CLIENT)),
                    Map.entry("timeScreen", timeScreen), Map.entry("monitorScreen", monitorScreen),
                    Map.entry("monitorPacket", monitorPacket),
                    Map.entry("timeAcknowledged", timeAcknowledged),
                    Map.entry("monitorAcknowledged", monitorAcknowledged),
                    Map.entry("monitorScreenAcknowledged", monitorScreenAcknowledged),
                    Map.entry("controlSent", controlSent),
                    Map.entry("correlatedSnapshots", DebugHub.consumedContexts()),
                    Map.entry("rotateRequests", rotateRequests),
                    Map.entry("guideFailureProbed", guideFailureProbed),
                    Map.entry("failureType", failure))),
                    StandardCharsets.UTF_8);
        } catch (Exception error) { LOG.error("DEBUG_DRIVER client receipt failure", error); }
    }
}
