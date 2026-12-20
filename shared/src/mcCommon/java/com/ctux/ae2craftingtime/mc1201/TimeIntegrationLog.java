package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.IntegrationDiagnostics;
import com.ctux.ae2craftingtime.core.IntegrationRead;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import com.ctux.ae2craftingtime.core.OptionFeature;
import java.util.Map;
import java.util.function.Function;
import org.slf4j.LoggerFactory;

/** Presentation diagnostics are independent of Core's data-adapter report. */
public final class TimeIntegrationLog {
    private static volatile IntegrationDiagnostics diagnostics;
    private static boolean split() { return ServerOptionsRuntime.coreOwnership(); }

    public static synchronized void start(String target, boolean client, String loader,
            Function<String, String> versions, Map<String, IntegrationSelection.Decision> selections) {
        if (!split()) { IntegrationLog.start(target, client, loader, versions, selections); return; }
        if (diagnostics != null) return;
        var logger = LoggerFactory.getLogger("ae2craftingtime");
        logger.info("TIME_ENGINE presentation_context target={} side={} version={}",
                target, client ? "client" : "dedicated_server", versions.apply("ae2craftingtime"));
        var owned = new java.util.ArrayList<>(IntegrationDiagnostics.UI);
        owned.addAll(java.util.List.of("config-registration", "network-registration",
                "client-network-registration", "key-registration"));
        diagnostics = new IntegrationDiagnostics(target, client, versions, selections, event -> {
            switch (event.level()) {
                case "ERROR" -> logger.error(event.message(), event.cause());
                case "WARN" -> logger.warn(event.message(), event.cause());
                default -> logger.info(event.message());
            }
        }, "ae2craftingtime", owned);
    }

    public static void required(String capability, Runnable action) {
        if (!split()) IntegrationLog.required(capability, action);
        else diagnostics.required(capability, action);
    }
    public static void configuration() {
        if (!split()) { IntegrationLog.configuration(); return; }
        var report = diagnostics;
        if (report != null) {
            report.configureProfiling(ServerOptionsRuntime.enabled(OptionFeature.PROFILING));
            report.configureGroup("ae2ct", true);
        }
    }
    public static void summary() {
        if (!split()) IntegrationLog.summary();
        else diagnostics.summary();
    }
    public static void observe(String id, String capability) {
        if (!split()) IntegrationLog.observe(id, capability);
        else if (diagnostics != null) diagnostics.observe(id, capability);
    }
    public static boolean available(String id) {
        if (split() && java.util.Set.of("neoecoae", "ae2lt", "appmek").contains(id))
            return IntegrationLog.available(id);
        return split() ? diagnostics != null && diagnostics.available(id) : IntegrationLog.available(id);
    }
    public static boolean disabled(String id, String capability) {
        return split() ? diagnostics != null && diagnostics.disabled(id, capability)
                : IntegrationLog.disabled(id, capability);
    }
    public static void fail(String id, String capability, String reason, boolean fatal, Throwable failure) {
        if (!split()) IntegrationLog.fail(id, capability, reason, fatal, failure);
        else if (diagnostics != null) diagnostics.fail(id, capability, reason, fatal, failure);
    }
    public static void disable(String id, IntegrationRead.Failure failure) {
        if (!split()) IntegrationLog.disable(id, failure);
        else if (diagnostics != null) diagnostics.disable(id, failure.getMessage(), failure.getCause());
    }
    public static void growth(String capability, int before, int after) {
        if (!split()) IntegrationLog.growth(capability, before, after);
        else if (diagnostics != null) diagnostics.growth(capability, before, after);
    }
    public static void wireless(String screen, boolean card) {
        if (!split()) IntegrationLog.wireless(screen, card);
        else if (diagnostics != null) diagnostics.wireless(screen, card);
    }
    public static boolean treeEnabled() { return available("ae2ct"); }
    private TimeIntegrationLog() { }
}
