package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DebugIntegrationDecisionTest {
    @Test void selectionAndProjectionUseOnlySanitizedAdapterIdentity() {
        var events = new ArrayList<DebugEvent>();
        var selected = new IntegrationSelection.Decision("neoeco", "20.5+private", "external-bridge",
                "selected", Set.of(), List.of());
        var incompatible = new IntegrationSelection.Decision("advanced_ae", null, "",
                "no_compatible_variant", Set.of(), List.of());
        DebugIntegrationDecision.report(DebugEvent.Side.SERVER, selected, false);
        DebugHub.install(DebugEvent.Side.SERVER, events::add);
        try {
            DebugIntegrationDecision.report(DebugEvent.Side.SERVER, selected, false);
            DebugIntegrationDecision.report(DebugEvent.Side.SERVER, selected, true);
            DebugIntegrationDecision.report(DebugEvent.Side.SERVER, incompatible, false);
            DebugIntegrationDecision.report(DebugEvent.Side.SERVER, incompatible, true);
            for (var reason : List.of("absent", "unsupported_target", "wrong_side")) {
                DebugIntegrationDecision.report(DebugEvent.Side.SERVER,
                        new IntegrationSelection.Decision("missing_addon", null, "", reason,
                                Set.of(), List.of()), false);
            }
            assertEquals(List.of(DebugEvent.Kind.INTEGRATION_SELECTED,
                    DebugEvent.Kind.INTEGRATION_INCOMPATIBLE,
                    DebugEvent.Kind.INTEGRATION_INCOMPATIBLE,
                    DebugEvent.Kind.INTEGRATION_INCOMPATIBLE,
                    DebugEvent.Kind.CAPABILITY, DebugEvent.Kind.CAPABILITY,
                    DebugEvent.Kind.CAPABILITY),
                    events.stream().map(DebugEvent::kind).toList());
            assertEquals(List.of("ae2craftingcore:integration/neoeco/20.5_private/external-bridge",
                    "ae2craftingcore:integration_projection/neoeco/20.5_private/external-bridge",
                    "ae2craftingcore:integration/advanced_ae/unknown/none",
                    "ae2craftingcore:integration_projection/advanced_ae/unknown/cpu_dispatch"),
                    events.subList(0, 4).stream().map(DebugEvent::resource).toList());
            assertEquals(DebugEvent.Outcome.AVAILABLE, events.get(0).outcome());
            assertTrue(events.subList(1, 4).stream()
                    .allMatch(event -> event.outcome() == DebugEvent.Outcome.MISSING));
            assertEquals(DebugEvent.Outcome.MISSING, events.get(4).outcome());
            assertEquals(DebugEvent.Outcome.SKIPPED, events.get(5).outcome());
            assertEquals(DebugEvent.Outcome.SKIPPED, events.get(6).outcome());
        } finally { DebugHub.close(DebugEvent.Side.SERVER); }
    }

    @Test void missingRequiredMemberFlowsFromContractThroughSelectorToSanitizedDiagnostic() {
        var events = new ArrayList<DebugEvent>();
        DebugHub.install(DebugEvent.Side.SERVER, events::add);
        try {
            var candidate = new IntegrationSelection.Candidate("advanced_ae", "cpu_dispatch",
                    Set.of("1.21.1-neoforge"), false, Set.of("AdvancedCraftingCpuLogicMixin"),
                    List.of(new IntegrationContract.Member("addon/ActualCpu", "method:executeCrafting",
                            "\\(\\)V")));
            var selector = new IntegrationSelection(List.of(candidate), "1.21.1-neoforge", false,
                    id -> "1.0.0", selected -> IntegrationContract.check(selected.contract(),
                            owner -> new IntegrationContract.ClassInfo("java/lang/Object", Map.of())),
                    decision -> DebugIntegrationDecision.report(DebugEvent.Side.SERVER, decision, true));
            assertFalse(selector.shouldApply("AdvancedCraftingCpuLogicMixin"));
            assertEquals("no_compatible_variant", selector.snapshot().get("advanced_ae").reason());
            assertEquals(1, events.size());
            var event = events.get(0);
            assertEquals(DebugEvent.Kind.INTEGRATION_INCOMPATIBLE, event.kind());
            assertEquals("ae2craftingcore:integration_projection/advanced_ae/1.0.0/cpu_dispatch",
                    event.resource());
            assertFalse(event.toString().contains("ActualCpu"));
        } finally { DebugHub.close(DebugEvent.Side.SERVER); }
    }
}
