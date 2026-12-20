package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DebugIntegrationDecisionTest {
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
