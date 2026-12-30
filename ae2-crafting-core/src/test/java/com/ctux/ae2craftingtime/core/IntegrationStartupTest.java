package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IntegrationStartupTest {
    @ParameterizedTest
    @CsvSource({
        "appliedenhancements, false, false, target_not_supported",
        "merequester, false, false, dedicated_server",
        "aeinfinitybooster, true, false, mod_absent",
        "aeinfinitybooster, true, true, no_owned_adapter",
        "merequester, true, true, preflight_missing_member"
    })
    void earlierExclusionsTakePrecedenceOverRejectedPreflight(
            String id, boolean client, boolean installed, String reason) {
        var events = new ArrayList<String>();
        var rejection =
                new IntegrationSelection.Decision(
                        id, "1", "", "missing_member", Set.of(), List.of());
        var report =
                new IntegrationDiagnostics(
                        "1.20.1-fabric",
                        client,
                        mod -> installed ? "1" : null,
                        Map.of(id, rejection),
                        event -> events.add(event.message()));

        var startup =
                events.stream().filter(line -> line.startsWith("integration=" + id + " ")).toList();
        assertEquals(1, startup.size());
        assertTrue(
                startup.get(0)
                        .endsWith("phase=startup state=skipped reason=" + reason + " pending=[]"));
        int count = events.size();
        report.configureGroup(id, false);
        report.configureGroup(id, true);
        assertFalse(report.available(id));
        assertEquals(IntegrationDiagnostics.Outcome.SKIPPED, report.outcome(id));
        assertEquals(count, events.size());
    }

    @Test
    void aliasKeepsCatalogIdentityAndWaitsForRealEvidence() {
        var events = new ArrayList<String>();
        var report =
                new IntegrationDiagnostics(
                        "1.21.1-neoforge",
                        true,
                        mod -> mod.equals("ae2insertexportcard") ? "1.2" : null,
                        Map.of(),
                        event -> events.add(event.message()));

        var order = new ArrayList<>(List.of("ae2craftingtime"));
        IntegrationDiagnostics.CATALOG.forEach(entry -> order.add(entry.id()));
        assertEquals(
                order,
                events.stream()
                        .map(line -> line.substring("integration=".length(), line.indexOf(' ')))
                        .toList());
        var id = "ae2importexportcard";
        assertEquals(
                "integration=ae2importexportcard mod=ae2insertexportcard version=1.2 mode=adapter variant=none"
                        + " phase=startup state=pending reason=awaiting_hook pending=[tooltip]",
                events.get(order.indexOf(id)));
        assertTrue(report.available(id));
        assertEquals(IntegrationDiagnostics.Outcome.PENDING, report.outcome(id));
        report.observe(id, "tooltip");
        assertEquals(IntegrationDiagnostics.Outcome.INITIALIZED, report.outcome(id));
    }
}
