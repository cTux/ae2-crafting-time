package com.ctux.split.debug.driver;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.split.core.client.CoreClientSettings;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Connected client witness; all gameplay requests use installed production modules. */
public final class DebugDriverClient {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingdebugdriver");
    private static final boolean ACTIVE = "debug-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static final String CASE = System.getProperty("ae2craftingdebug.test.case", "");
    private static DebugGraphSpec graph;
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
    private static boolean guideAvailable;
    private static boolean guideAcknowledged;

    private DebugDriverClient() { }
    public static void initialize() { if (ACTIVE) DebugDriverClientPlatform.register(); }

    public static void tick() {
        if (!ACTIVE || stopped) return;
        var client = Minecraft.getInstance();
        try {
            if (++ticks > 3600) throw new IllegalStateException("Debug client deadline exceeded");
            if (graph == null) graph = DebugGraphSpec.forCase(CASE);
            var current = client.getConnection();
            if (current == null || client.player == null || !CoreClientSettings.connected()) return;
            if (connection != current) {
                if (heldToken != null)
                    throw new IllegalStateException("Debug held-job client connection changed");
                connection = current; connectedTicks = 0;
            }
            connectedTicks++;
            if (DebugDriverPlatform.loaded("ae2craftingdebug") != graph.clientDebugMod())
                throw new IllegalStateException("Client Debug mod graph differs from case");
            if (graph.clientLog() && !DebugHub.enabled(DebugEvent.Side.CLIENT) && connectedTicks < 100) return;
            if (DebugHub.enabled(DebugEvent.Side.CLIENT) != graph.clientLog())
                throw new IllegalStateException("Client Debug installation differs from case");
            if (CASE.equals("rotate") && rotateRequests < 64 && connectedTicks % 3 == 0) {
                CoreClientSettings.request();
                rotateRequests++;
            }
            boolean optional = graph.time() || graph.monitor() || graph.guide();
            if (DebugDriverPlatform.loaded("ae2craftingtime") != graph.time() ||
                    DebugDriverPlatform.loaded("ae2issuesmonitor") != graph.monitor() ||
                    DebugDriverPlatform.loaded("ae2craftingguide") != graph.guide())
                throw new IllegalStateException("Client optional feature graph differs from case");
            if (optional) {
                if (heldToken == null) heldToken = held();
                if (heldToken == null) return;
                if (graph.time()) timeScreen |= DebugDriverOptionalTimeClient.tick(client, connectedTicks);
                if (graph.monitor()) {
                    var seen = DebugDriverOptionalMonitorClient.tick(client, expectedProvider, expectedDimension);
                    monitorScreen |= seen.screen();
                    monitorPacket |= seen.packet();
                }
                if (graph.time() && !timeAcknowledged && timeScreen &&
                        DebugDriverOptionalTimeClient.hasSnapshot()) {
                    if (!bothDebug() || (heldToken.equals(DebugHub.lastConsumedToken()) &&
                            DebugHub.observed(DebugEvent.Side.CLIENT, heldToken,
                                    DebugEvent.Kind.REPLY_RECEIVED) &&
                            DebugHub.observed(DebugEvent.Side.CLIENT, heldToken,
                                    DebugEvent.Kind.DISPLAY))) {
                        acknowledgement("debug-time-ack.json", bothDebug() ? heldToken : "");
                        timeAcknowledged = true;
                    }
                }
                if (graph.time() && timeAcknowledged && !controlSent && timeScreen) {
                    controlSent = DebugDriverOptionalTimeClient.requestLocate();
                }
                if (graph.guide() && !guideAcknowledged) {
                    guideAvailable = DebugDriverOptionalGuide.availableChapters(graph.time(), graph.monitor());
                    guideFailureProbed = DebugDriverOptionalGuide.missingLoadedChapter();
                    if (!guideAvailable || !guideFailureProbed)
                        throw new IllegalStateException("Installed Guide chapter probe failed");
                    acknowledgement("debug-guide-ack.json", bothDebug() ? heldToken : "");
                    guideAcknowledged = true;
                }
                if (graph.monitor() && monitorScreen && !monitorScreenAcknowledged) {
                    acknowledgement("debug-monitor-screen.json", bothDebug() ? heldToken : "");
                    monitorScreenAcknowledged = true;
                }
                if (graph.monitor() && monitorScreenAcknowledged && !monitorAcknowledged && monitorPacket) {
                    acknowledgement("debug-monitor-ack.json", bothDebug() ? heldToken : "");
                    monitorAcknowledged = true;
                }
            }
            if (!receipt && connectedTicks > (CASE.equals("rotate") ? 240 : 100) &&
                    (!CASE.equals("rotate") || rotateRequests == 64) &&
                    (!graph.time() || (timeAcknowledged && controlSent)) &&
                    (!graph.guide() || guideAcknowledged) &&
                    (!graph.monitor() || monitorAcknowledged) &&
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

    private static boolean bothDebug() { return graph.correlateTime(); }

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
                    Map.entry("guideAvailable", guideAvailable),
                    Map.entry("guideAcknowledged", guideAcknowledged),
                    Map.entry("failureType", failure))),
                    StandardCharsets.UTF_8);
        } catch (Exception error) { LOG.error("DEBUG_DRIVER client receipt failure", error); }
    }
}
