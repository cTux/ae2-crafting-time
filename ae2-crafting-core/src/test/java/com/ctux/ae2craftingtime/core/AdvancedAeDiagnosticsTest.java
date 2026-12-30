package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class AdvancedAeDiagnosticsTest {
    private static final String ADDON = "advanced_ae";
    private static final String CORE = "ae2craftingcore";
    private static final String TARGET = "1.20.1-forge";
    private final List<IntegrationDiagnostics.Event> events = new ArrayList<>();

    private IntegrationDiagnostics start(String version) {
        Function<String, String> versions =
                id ->
                        switch (id) {
                            case ADDON -> version;
                            case CORE, "appmek" -> "1";
                            default -> null;
                        };
        var selection =
                new IntegrationSelection(
                        CoreIntegrationCatalog.CANDIDATES,
                        TARGET,
                        false,
                        versions,
                        candidate -> null,
                        decision -> {});
        assertEquals(version != null, selection.shouldApply("AdvancedCraftingCpuLogicMixin"));
        return new IntegrationDiagnostics(
                TARGET, false, versions, selection.snapshot(), events::add, CORE);
    }

    @Test
    void absentAddonSkipsEvenAnUnexpectedCallback() {
        var absent = start(null);
        assertFalse(absent.available(ADDON));
        absent.observe(ADDON, "cpu-output");
        assertEquals(IntegrationDiagnostics.Outcome.SKIPPED, absent.outcome(ADDON));
    }

    @Test
    void disabledProfilingCannotProduceJobEvidence() {
        var installed = start("1.3.6-1.20.1");
        installed.configureProfiling(false);
        for (var capability : IntegrationDiagnostics.CPU) {
            installed.observe(ADDON, capability);
            assertTrue(observed(ADDON, capability, "skipped", "config_disabled"));
            assertFalse(observed(ADDON, capability, "confirmed", "hook_observed"));
        }
        installed.configureProfiling(true);
        assertEquals(IntegrationDiagnostics.Outcome.PENDING, installed.outcome(ADDON));
    }

    @Test
    void idleCapacityAndSharedHooksCannotProveAQuantumComputerCraft() {
        var report = start("1.3.6-1.20.1");
        report.observe(ADDON, "cpu-capacity");
        for (var capability : IntegrationDiagnostics.CPU) report.observe(CORE, capability);
        assertTrue(observed("appmek", "cpu-output", "confirmed", "shared_hooks_observed"));
        assertEquals(IntegrationDiagnostics.Outcome.PENDING, report.outcome(ADDON));
        assertTrue(events.stream().allMatch(event -> event.level().equals("INFO")));

        report.observe(ADDON, "cpu-submit");
        report.observe(ADDON, "cpu-dispatch");
        report.observe(ADDON, "cpu-finish");
        var missing = assertThrows(AssertionError.class, this::requireCompletedCraft);
        assertTrue(missing.getMessage().contains("cpu-output"));
        assertEquals(IntegrationDiagnostics.Outcome.PENDING, report.outcome(ADDON));
    }

    @Test
    void advancedAeJobHooksSatisfyTheCraftWithoutMenuRouting() {
        var report = start("1.3.6-1.20.1");
        report.observe(ADDON, "cpu-submit");
        report.observe(ADDON, "cpu-dispatch");
        report.observe(ADDON, "cpu-output");
        report.observe(ADDON, "cpu-finish");
        requireCompletedCraft();
    }

    // Only the controlled craft has this deadline. Menu selection is a separate capability.
    private void requireCompletedCraft() {
        for (var capability : List.of("cpu-submit", "cpu-dispatch", "cpu-output", "cpu-finish")) {
            assertTrue(
                    observed(ADDON, capability, "confirmed", "hook_observed"),
                    ADDON + " missing " + capability);
        }
    }

    private boolean observed(String addon, String capability, String state, String reason) {
        for (var event : events) {
            var message = event.message();
            if (message.startsWith("integration=" + addon + " ")
                    && message.contains("capability=" + capability + " state=" + state + " ")
                    && message.contains("reason=" + reason)) return true;
        }
        return false;
    }
}
