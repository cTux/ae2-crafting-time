package com.ctux.split.debug.driver;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.split.core.driver.CoreDriverScenario;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Observes the M3 native job and exercises optional consumers on the same held job. */
public final class DebugDriverScenario {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingdebugdriver");
    private static final Set<String> CASES = Set.of("debug", "full", "removed", "client", "server",
            "rotate", "failed", "core");
    private static MinecraftServer active;
    private static String world;
    private static String selected;
    private static String status = "INIT";
    private static int started;
    private static int joinedAt;
    private static int heldAt;
    private static int stage;
    private static boolean timeOpened;
    private static boolean monitorPage;
    private static boolean highlight;
    private static String token;
    private static boolean timeAcknowledged;
    private static boolean monitorAcknowledged;
    private static boolean contractProjection;

    private DebugDriverScenario() { }

    public static void tick(MinecraftServer server) {
        if (!"debug-engine".equals(System.getProperty("ae2craftingtime.test.scenario"))) return;
        if (active != server) reset(server);
        if (status.equals("PASS") || status.equals("FAIL")) return;
        try {
            if (status.equals("INIT")) {
                if (started == 0) started = server.getTickCount();
                initialize(server);
                if (status.equals("INIT")) return;
            }
            if (CoreDriverScenario.debugPlayer() != null && joinedAt == 0)
                joinedAt = server.getTickCount();
            if (joinedAt == 0 && server.getTickCount() - started > 3600)
                throw new IllegalStateException("Debug login deadline exceeded");
            if (joinedAt != 0 && server.getTickCount() - joinedAt > 2400)
                throw new IllegalStateException("Debug native joined scenario deadline exceeded");
            var phase = CoreDriverScenario.debugPhase();
            if (phase.equals("FAILED")) throw new IllegalStateException("Core native job failed");
            if (CoreDriverScenario.debugIncidentActive()) exerciseHeldJob(server);
            if (phase.equals("DONE")) {
                boolean optional = !selected.equals("debug") && !selected.equals("core");
                if (optional && (!timeOpened || !timeAcknowledged || !monitorPage ||
                        !highlight || !monitorAcknowledged))
                    throw new IllegalStateException("Full optional consumer path was not exercised");
                status = "PASS";
                receipt("PASS", null);
                LOG.info("DEBUG_DRIVER SERVER_PASS case={} world={} same_job=true time={} monitor={} highlight={}",
                        selected, world, timeOpened, monitorPage, highlight);
            }
        } catch (Exception error) {
            status = "FAIL";
            receipt("FAIL", error.getClass().getSimpleName());
            LOG.error("DEBUG_DRIVER SERVER_FAIL stage={}", stage, error);
        }
    }

    private static void initialize(MinecraftServer server) throws java.io.IOException {
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        world = root.getFileName().toString();
        selected = System.getProperty("ae2craftingdebug.test.case", "");
        if (!world.matches("debug-[a-f0-9]{12}") || !CASES.contains(selected) ||
                !Files.isRegularFile(root.resolve(".debug-disposable")) ||
                !world.equals(Files.readString(root.resolve(".debug-disposable"), StandardCharsets.US_ASCII).trim()) ||
                !Files.isRegularFile(root.resolve(".ae2-crafting-core-fixture.json")))
            throw new IllegalStateException("Debug disposable identity is invalid");
        var coreMarker = com.google.gson.JsonParser.parseString(Files.readString(
                root.resolve(".ae2-crafting-core-fixture.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        if (!"ae2-crafting-core".equals(coreMarker.get("sourceFixtureId").getAsString()) ||
                !"debug".equals(coreMarker.get("mode").getAsString()))
            throw new IllegalStateException("Debug scenario requires a native same-job Core marker");
        boolean expected = !Set.of("removed", "client", "core", "failed").contains(selected);
        boolean installed = !Set.of("removed", "client", "core").contains(selected);
        if (DebugDriverPlatform.loaded("ae2craftingdebug") != installed)
            throw new IllegalStateException("Server Debug mod graph differs from case");
        if (expected && !DebugHub.enabled(DebugEvent.Side.SERVER) &&
                server.getTickCount() - started < 100) return;
        if (DebugHub.enabled(DebugEvent.Side.SERVER) != expected)
            throw new IllegalStateException("Server Debug installation differs from case");
        if (Set.of("core", "debug").contains(selected) && (DebugDriverPlatform.loaded("ae2craftingtime") ||
                DebugDriverPlatform.loaded("ae2issuesmonitor") || DebugDriverPlatform.loaded("ae2craftingguide")))
            throw new IllegalStateException("Core/Debug case has optional feature mods");
        if (!selected.equals("core") && !selected.equals("debug") &&
                (!DebugDriverPlatform.loaded("ae2craftingtime") ||
                        !DebugDriverPlatform.loaded("ae2issuesmonitor") ||
                        !DebugDriverPlatform.loaded("ae2craftingguide")))
            throw new IllegalStateException("Full case lacks Time, Monitor or Guide");
        var contract = System.getProperty("ae2craftingdebug.test.contract", "");
        if (!contract.isEmpty() && !contract.equals("advanced_ae"))
            throw new IllegalStateException("Unreviewed Debug contract projection");
        if (contract.equals("advanced_ae")) {
            if (!selected.equals("debug") || !DebugDriverPlatform.loaded(contract) ||
                    !DebugHub.enabled(DebugEvent.Side.SERVER))
                throw new IllegalStateException("AdvancedAE projection requires Core+Debug and installed addon");
            var live = com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin
                    .snapshot().get(contract);
            if (live == null || !live.reason().equals("selected"))
                throw new IllegalStateException("Installed AdvancedAE adapter is not selected");
            var projected = com.ctux.split.core.driver.CoreMissingContractProjection.check(
                    contract, live.variant(), "method:executeCrafting", live.installedVersion());
            com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin
                    .reportDiagnosticDecision(DebugEvent.Side.SERVER, projected, true);
            contractProjection = true;
            LOG.info("DEBUG_DRIVER INCOMPATIBLE_CONTRACT dependency={} installed_version={} " +
                    "lost_capability=cpu_dispatch projection_only=true", contract, live.installedVersion());
        }
        status = "RUN";
        LOG.info("DEBUG_DRIVER SERVER_READY case={} world={} server_debug={}", selected, world, expected);
    }

    private static void exerciseHeldJob(MinecraftServer server) {
        if (heldAt == 0) {
            heldAt = server.getTickCount();
            token = DebugHub.job(CoreDriverScenario.debugCpu());
            if (DebugHub.enabled(DebugEvent.Side.SERVER) && token == null)
                throw new IllegalStateException("Active native job has no Debug correlation");
            writeControl("debug-held.json", token == null ? "" : token);
        }
        if (selected.equals("core") || selected.equals("debug")) {
            if (server.getTickCount() - heldAt >= 100) CoreDriverScenario.allowDebugRecovery();
            return;
        }
        if (stage == 0) {
            DebugDriverOptionalTime.open(CoreDriverScenario.debugPlayer(), CoreDriverScenario.debugTerminal());
            timeOpened = true;
            stage = 1;
            return;
        }
        if (stage == 1 && readAcknowledgement("debug-time-ack.json")) {
            if (DebugHub.enabled(DebugEvent.Side.SERVER) &&
                    !DebugHub.observed(DebugEvent.Side.SERVER, token, DebugEvent.Kind.NOTIFICATION)) return;
            timeAcknowledged = true;
            stage = 2;
        }
        if (stage >= 2 && !highlight) {
            var result = DebugDriverOptionalMonitor.tick(CoreDriverScenario.debugPlayer(),
                    CoreDriverScenario.debugGrid(), CoreDriverScenario.debugTerminal(),
                    readAcknowledgement("debug-monitor-screen.json"));
            monitorPage |= result.page();
            highlight |= result.highlight();
        }
        if (highlight && readAcknowledgement("debug-monitor-ack.json")) {
            if (DebugHub.enabled(DebugEvent.Side.SERVER) &&
                    !DebugHub.observed(DebugEvent.Side.SERVER, token,
                            DebugEvent.Kind.MONITOR_HIGHLIGHT)) return;
            monitorAcknowledged = true;
            CoreDriverScenario.allowDebugRecovery();
        }
    }

    private static Path control() {
        var path = Path.of(System.getProperty("ae2craftingtime.test.control", ""));
        if (!path.isAbsolute() || !world.matches("debug-[a-f0-9]{12}"))
            throw new IllegalStateException("Debug control directory is invalid");
        return path;
    }

    private static void writeControl(String name, String correlation) {
        try {
            var directory = control();
            Files.createDirectories(directory);
            var data = new java.util.HashMap<String, Object>();
            data.put("world", world);
            data.put("token", correlation);
            if (name.equals("debug-held.json")) {
                var provider = CoreDriverScenario.debugTerminal().east(4);
                data.put("providerX", provider.getX());
                data.put("providerY", provider.getY());
                data.put("providerZ", provider.getZ());
                data.put("dimension", DebugDriverPlatform.dimension(CoreDriverScenario.debugPlayer()));
            }
            var value = new Gson().toJson(data);
            var temporary = directory.resolve(name + ".tmp");
            Files.writeString(temporary, value, StandardCharsets.UTF_8);
            Files.move(temporary, directory.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException error) { throw new IllegalStateException("Debug control write failed", error); }
    }

    private static boolean readAcknowledgement(String name) {
        var path = control().resolve(name);
        if (!Files.isRegularFile(path)) return false;
        try {
            var data = com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if (!world.equals(data.get("world").getAsString())) return false;
            String clientToken = data.get("token").getAsString();
            boolean both = (selected.equals("full") || selected.equals("rotate"));
            return both ? token != null && token.equals(clientToken) : clientToken.isEmpty();
        } catch (RuntimeException | java.io.IOException error) { return false; }
    }

    private static void receipt(String result, String failure) {
        try {
            var output = Path.of(System.getProperty("ae2craftingtime.test.output", ""));
            if (!output.isAbsolute()) return;
            Files.createDirectories(output);
            var data = Map.ofEntries(
                    Map.entry("result", result), Map.entry("case", selected == null ? "" : selected),
                    Map.entry("world", world == null ? "" : world),
                    Map.entry("corePhase", CoreDriverScenario.debugPhase()),
                    Map.entry("sameJobStalled", heldAt != 0), Map.entry("timeOpened", timeOpened),
                    Map.entry("timeAcknowledged", timeAcknowledged),
                    Map.entry("monitorPage", monitorPage), Map.entry("monitorHighlight", highlight),
                    Map.entry("monitorAcknowledged", monitorAcknowledged),
                    Map.entry("contractProjection", contractProjection),
                    Map.entry("serverDebug", DebugHub.enabled(DebugEvent.Side.SERVER)),
                    Map.entry("jobToken", token == null ? "" : token),
                    Map.entry("failureType", failure == null ? "" : failure));
            Files.writeString(output.resolve("debug-server.json"), new Gson().toJson(data), StandardCharsets.UTF_8);
        } catch (Exception error) { LOG.error("DEBUG_DRIVER receipt failure", error); }
    }

    private static void reset(MinecraftServer server) {
        active = server; world = null; selected = null; status = "INIT"; started = 0; joinedAt = 0;
        heldAt = 0; stage = 0; timeOpened = false; timeAcknowledged = false;
        monitorPage = false; highlight = false; monitorAcknowledged = false;
        contractProjection = false; token = null;
        if (DebugDriverPlatform.loaded("ae2issuesmonitor")) DebugDriverOptionalMonitor.reset();
    }
}
