package com.ctux.ae2craftingtime.core;

/** Sanitized translation of an actual integration selector decision. */
public final class DebugIntegrationDecision {
    private DebugIntegrationDecision() { }

    public static void report(DebugEvent.Side side, IntegrationSelection.Decision decision,
            boolean projection) {
        if (!DebugHub.enabled(side)) return;
        var kind = decision.reason().equals("selected") && !projection
                ? DebugEvent.Kind.INTEGRATION_SELECTED : switch (decision.reason()) {
                    case "absent", "unsupported_target", "wrong_side" -> DebugEvent.Kind.CAPABILITY;
                    default -> DebugEvent.Kind.INTEGRATION_INCOMPATIBLE;
                };
        var outcome = kind == DebugEvent.Kind.INTEGRATION_SELECTED
                ? DebugEvent.Outcome.AVAILABLE : kind == DebugEvent.Kind.CAPABILITY &&
                !decision.reason().equals("absent") ? DebugEvent.Outcome.SKIPPED : DebugEvent.Outcome.MISSING;
        var version = decision.installedVersion() == null ? "unknown" : decision.installedVersion()
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        var capability = projection && decision.dependency().equals("advanced_ae")
                ? "cpu_dispatch" : decision.variant().isBlank() ? "none" : decision.variant();
        var resource = DebugEvent.safeResource("ae2craftingcore:" +
                (projection ? "integration_projection/" : "integration/") + decision.dependency() + "/" +
                version + "/" + capability);
        DebugHub.emit(side, () -> DebugEvent.of(side, DebugEvent.Module.CORE,
                kind, null, resource, outcome));
    }
}
