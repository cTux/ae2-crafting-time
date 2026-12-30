package com.ctux.ae2craftingtime.testdriver;

import com.ctux.ae2craftingtime.core.IntegrationCatalog;
import com.ctux.ae2craftingtime.core.CoreIntegrationCatalog;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The driver enforces the newest contract, with explicit cases for retained contracts. */
final class AdapterSmokePolicy {
    private static final Map<String, String> DEPENDENCIES = Map.ofEntries(
            Map.entry("merequester-read-recovery", "merequester"), Map.entry("neoeco-cpu", "neoecoae"),
            Map.entry("advancedae-cpu", "advanced_ae"), Map.entry("lightningtech-cpu", "ae2lt"),
            Map.entry("merequester-screen", "merequester"), Map.entry("neoeco-fastpath-cpu", "neoecoae"),
            Map.entry("neoeco-pending-cpu", "neoecoae"), Map.entry("neoeco-long-batch-cpu", "neoecoae"),
            Map.entry("neoeco-status-cpu", "neoecoae"),
            Map.entry("data-energistics-trinity-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-counted-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-reload-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-cancel-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-global-option-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-provider-cpu", "data_energistics"),
            Map.entry("data-energistics-trinity-admission-cpu", "data_energistics"));
    private static final Map<String, String> LEGACY_FORGE_NEOECO = Map.of(
            "neoeco-pending-cpu", "pending-accounting", "neoeco-long-batch-cpu", "batched-long");

    private static boolean coreData(String dependency) {
        return dependency.equals("thunderbolt") || dependency.equals("data_energistics") || dependency.equals("neoecoae") || dependency.equals("advanced_ae") || dependency.equals("ae2lt");
    }

    static Map<String, IntegrationSelection.Decision> selectedAdapters() {
        var time = com.ctux.ae2craftingtime.integration.IntegrationMixinPlugin.snapshot();
        if (!ServerOptionsRuntime.coreOwnership()) return time;
        return mergeSelected(time, com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin.snapshot());
    }

    static Map<String, IntegrationSelection.Decision> mergeSelected(
            Map<String, IntegrationSelection.Decision> time,
            Map<String, IntegrationSelection.Decision> core) {
        var combined = new HashMap<>(time);
        core.forEach((dependency, decision) -> {
            if (coreData(dependency)) combined.put(dependency, decision);
        });
        return Map.copyOf(combined);
    }

    static void verifyRuntime(String target, String scenario, String language) {
        verify(target, scenario, language, selectedAdapters(), ServerOptionsRuntime.coreOwnership());
    }

    static void verifyCpu(String target, String scenario, DispatchObservation.Snapshot observed) {
        var dependency = DEPENDENCIES.getOrDefault(scenario, "");
        if (target.equals("1.21.1-neoforge") && dependency.equals("neoecoae")
                && (observed.scopeType().equals("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic")
                || observed.scopeType().equals("cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic"))) return;
        var expected = switch (dependency) {
            case "neoecoae" -> target.equals("26.1.2-neoforge")
                    ? "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic"
                    : target.equals("1.21.1-neoforge")
                    ? "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic"
                    : "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic";
            case "advanced_ae" -> "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU";
            case "ae2lt" -> "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic";
            case "data_energistics" -> "com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu";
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
        verify(target, scenario, language, decisions, false);
    }

    static void verify(String target, String scenario, String language,
            Map<String, IntegrationSelection.Decision> decisions, boolean split) {
        if (!language.equals("en_us")) throw new IllegalStateException("Smoke requires English: " + language);
        var dependency = DEPENDENCIES.get(scenario);
        if (dependency == null) return;
        List<IntegrationSelection.Candidate> candidates = split && coreData(dependency)
                ? CoreIntegrationCatalog.CANDIDATES : IntegrationCatalog.CANDIDATES;
        var catalogue = new IntegrationSelection(candidates, target, true,
                id -> null, candidate -> null, decision -> {});
        var legacy = LEGACY_FORGE_NEOECO.get(scenario);
        if (legacy != null && !target.equals("1.20.1-forge")) {
            throw new IllegalStateException("Retained NeoEco case requires Forge 1.20.1");
        }
        var expected = legacy == null ? catalogue.newestVariant(dependency) : legacy;
        if (expected.isEmpty()) return; // Native coverage can exist without a custom adapter on this target.
        var actual = decisions.get(dependency);
        if (actual != null && dependency.equals("data_energistics") && "3.3.5".equals(actual.installedVersion()))
            expected = "trinity-3-3-5";
        if (actual != null && target.equals("1.21.1-neoforge") && dependency.equals("neoecoae")) {
            if ("21.3.2".equals(actual.installedVersion())) expected = "grid-long";
            if ("21.2.0-beta4".equals(actual.installedVersion())) expected = "execution-lifecycle";
            if ("21.1.1".equals(actual.installedVersion())) expected = "batched-int";
        }
        if (actual == null || !actual.variant().equals(expected)) {
            throw new IllegalStateException("Smoke requires adapter " + dependency + "/" + expected
                    + "; selected=" + actual);
        }
    }

    private AdapterSmokePolicy() {}
}
