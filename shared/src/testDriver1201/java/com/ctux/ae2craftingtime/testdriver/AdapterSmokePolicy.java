package com.ctux.ae2craftingtime.testdriver;

import com.ctux.ae2craftingtime.core.IntegrationCatalog;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import java.util.Map;

/** The driver enforces the newest contract, with explicit cases for retained contracts. */
final class AdapterSmokePolicy {
    private static final Map<String, String> DEPENDENCIES = Map.of(
            "merequester-read-recovery", "merequester", "neoeco-cpu", "neoecoae",
            "advancedae-cpu", "advanced_ae", "lightningtech-cpu", "ae2lt",
            "merequester-screen", "merequester", "neoeco-fastpath-cpu", "neoecoae",
            "neoeco-pending-cpu", "neoecoae", "neoeco-long-batch-cpu", "neoecoae", "neoeco-status-cpu", "neoecoae");
    private static final Map<String, String> LEGACY_FORGE_NEOECO = Map.of(
            "neoeco-pending-cpu", "pending-accounting", "neoeco-long-batch-cpu", "batched-long");

    static void verifyCpu(String target, String scenario, DispatchObservation.Snapshot observed) {
        var dependency = DEPENDENCIES.getOrDefault(scenario, "");
        var expected = switch (dependency) {
            case "neoecoae" -> target.equals("1.21.1-neoforge")
                    ? "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic"
                    : "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic";
            case "advanced_ae" -> "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU";
            case "ae2lt" -> "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic";
            default -> "";
        };
        if (expected.isEmpty() || IntegrationCatalog.CANDIDATES.stream()
                .noneMatch(c -> c.dependency().equals(dependency) && c.targets().contains(target))) return;
        if (target.equals("1.20.1-forge") && dependency.equals("neoecoae")
                && !LEGACY_FORGE_NEOECO.containsKey(scenario)
                && (observed.scopeType().equals("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU")
                        || observed.scopeType().equals("cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU"))) return;
        if (!expected.equals(observed.scopeType())) {
            throw new IllegalStateException("Smoke craft ran on " + observed.scopeType() + "; expected " + expected);
        }
    }

    static void verify(String target, String scenario, String language,
            Map<String, IntegrationSelection.Decision> decisions) {
        if (!language.equals("en_us")) throw new IllegalStateException("Smoke requires English: " + language);
        var dependency = DEPENDENCIES.get(scenario);
        if (dependency == null) return;
        var catalogue = new IntegrationSelection(IntegrationCatalog.CANDIDATES, target, true,
                id -> null, candidate -> null, decision -> {});
        var legacy = LEGACY_FORGE_NEOECO.get(scenario);
        if (legacy != null && !target.equals("1.20.1-forge")) {
            throw new IllegalStateException("Retained NeoEco case requires Forge 1.20.1");
        }
        var expected = legacy == null ? catalogue.newestVariant(dependency) : legacy;
        if (expected.isEmpty()) return; // Native coverage can exist without a custom adapter on this target.
        var actual = decisions.get(dependency);
        if (actual == null || !actual.variant().equals(expected)) {
            throw new IllegalStateException("Smoke requires adapter " + dependency + "/" + expected
                    + "; selected=" + actual);
        }
    }

    private AdapterSmokePolicy() {}
}
