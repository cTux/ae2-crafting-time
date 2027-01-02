package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ctux.ae2craftingtime.core.IntegrationSelection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AdapterSmokePolicyTest {
    @Test
    void countsFromAnotherCpuCannotProveTheRequestedAdapter() {
        var nativeCpu = snapshot("appeng.me.cluster.implementations.CraftingCPUCluster");
        for (var entry :
                Map.of(
                                "neoeco-cpu", "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic",
                                "advancedae-cpu",
                                        "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU",
                                "lightningtech-cpu",
                                        "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic")
                        .entrySet()) {
            assertThrows(
                    IllegalStateException.class,
                    () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", entry.getKey(), nativeCpu));
            assertDoesNotThrow(
                    () ->
                            AdapterSmokePolicy.verifyCpu(
                                    "1.20.1-forge", entry.getKey(), snapshot(entry.getValue())));
        }
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verifyCpu(
                                "26.1.2-neoforge", "lightningtech-cpu", nativeCpu));
        var moved = snapshot("cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPU");
        assertDoesNotThrow(
                () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", "neoeco-fastpath-cpu", moved));
        var grid =
                snapshot("cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic");
        assertDoesNotThrow(
                () -> AdapterSmokePolicy.verifyCpu("1.21.1-neoforge", "neoeco-cpu", grid));
        assertThrows(
                IllegalStateException.class,
                () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", "neoeco-cpu", grid));
        var externalEco = snapshot("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU");
        assertDoesNotThrow(
                () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", "neoeco-cpu", externalEco));
        assertThrows(
                IllegalStateException.class,
                () -> AdapterSmokePolicy.verifyCpu("1.21.1-neoforge", "neoeco-cpu", externalEco));
        assertDoesNotThrow(
                () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", "craft-plan", nativeCpu));
    }

    @Test
    void requiresConcreteNeoEcoExecutionForBoth26Cases() {
        var execution = snapshot("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic");
        for (var scenario : List.of("neoeco-cpu", "neoeco-fastpath-cpu")) {
            AdapterSmokePolicy.verifyCpu("26.1.2-neoforge", scenario, execution);
            for (var other :
                    List.of(
                            "appeng.me.cluster.implementations.CraftingCPUCluster",
                            "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic",
                            "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic"))
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                AdapterSmokePolicy.verifyCpu(
                                        "26.1.2-neoforge", scenario, snapshot(other)));
        }
    }

    @Test
    void checksExecutionAdapterOnlyForTheRetainedBeta() {
        var execution = snapshot("cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic");
        AdapterSmokePolicy.verifyCpu("1.21.1-neoforge", "neoeco-fastpath-cpu", execution);
        assertThrows(
                IllegalStateException.class,
                () -> AdapterSmokePolicy.verifyCpu("1.20.1-forge", "neoeco-cpu", execution));
        var legacy =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "21.1.1",
                        "batched-int",
                        "selected",
                        Set.of("NeoEcoIntBatchDispatchMixin"),
                        List.of());
        AdapterSmokePolicy.verify(
                "1.21.1-neoforge", "neoeco-cpu", "en_us", Map.of("neoecoae", legacy));
        AdapterSmokePolicy.verifyCpu(
                "1.21.1-neoforge",
                "neoeco-cpu",
                snapshot("cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic"));
        var beta =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "21.2.0-beta4",
                        "execution-lifecycle",
                        "selected",
                        Set.of("NeoEcoGridMixin"),
                        List.of());
        var retained =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "21.3.2",
                        "grid-long",
                        "selected",
                        Set.of("NeoEcoGridMixin"),
                        List.of());
        AdapterSmokePolicy.verify(
                "1.21.1-neoforge", "neoeco-fastpath-cpu", "en_us", Map.of("neoecoae", retained));
        var wrong =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "21.3.2",
                        "execution-lifecycle",
                        "selected",
                        Set.of("NeoEcoGridMixin"),
                        List.of());
        AdapterSmokePolicy.verify(
                "1.21.1-neoforge", "neoeco-cpu", "en_us", Map.of("neoecoae", beta));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.21.1-neoforge",
                                "neoeco-cpu",
                                "en_us",
                                Map.of("neoecoae", wrong)));
    }

    private static DispatchObservation.Snapshot snapshot(String type) {
        return new DispatchObservation.Snapshot(1, 1, 1, 1, 1, true, 0, type, 1);
    }

    @Test
    void requiresEnglishAndTheNewestApplicableAdapterWithoutBlockingNativeCoverage() {
        var old =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "20.3.0",
                        "pending-accounting",
                        "selected",
                        Set.of("ECOCraftingCpuLogicMixin", "NeoEcoPendingDispatchMixin"),
                        List.of());
        var current =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "20.4.2",
                        "batched-long",
                        "selected",
                        Set.of("ECOCraftingCpuLogicMixin", "NeoEcoLongBatchDispatchMixin"),
                        List.of());
        var external =
                new IntegrationSelection.Decision(
                        "neoecoae", "20.5.10", "external-cpu", "selected", Set.of(), List.of());
        assertThrows(
                IllegalStateException.class,
                () -> AdapterSmokePolicy.verify("1.20.1-forge", "craft-plan", "uk_ua", Map.of()));
        assertThrows(
                IllegalStateException.class,
                () -> AdapterSmokePolicy.verify("1.20.1-forge", "neoeco-cpu", "en_us", Map.of()));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge", "neoeco-cpu", "en_us", Map.of("neoecoae", old)));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-cpu",
                                "en_us",
                                Map.of("neoecoae", current)));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-cpu",
                                "en_us",
                                Map.of("neoecoae", external)));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-pending-cpu",
                                "en_us",
                                Map.of("neoecoae", old)));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-long-batch-cpu",
                                "en_us",
                                Map.of("neoecoae", current)));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-pending-cpu",
                                "en_us",
                                Map.of("neoecoae", current)));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.21.1-neoforge",
                                "neoeco-pending-cpu",
                                "en_us",
                                Map.of("neoecoae", old)));
        assertDoesNotThrow(
                () -> AdapterSmokePolicy.verify("1.20.1-forge", "craft-plan", "en_us", Map.of()));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "26.1.2-neoforge", "lightningtech-cpu", "en_us", Map.of()));
    }

    @Test
    void splitAdvancedCpuUsesCoreEvenWhenTimeHasNoDecision() {
        var selected =
                new IntegrationSelection.Decision(
                        "advanced_ae",
                        "26.1.7",
                        "advanced-cpu-26",
                        "selected",
                        Set.of("AdvancedCraftingCpuLogicMixin"),
                        List.of());
        var merged = AdapterSmokePolicy.mergeSelected(Map.of(), Map.of("advanced_ae", selected));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "26.1.2-neoforge", "advancedae-cpu", "en_us", merged, true));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "26.1.2-neoforge", "advancedae-cpu", "en_us", Map.of(), true));
    }

    @Test
    void splitUsesCoreSelectedDataAdaptersAndKeepsTimePresentationSelections() {
        var timeWheel =
                new IntegrationSelection.Decision(
                        "ae2lt",
                        "2.1.0-beta.5",
                        "time-wheel",
                        "selected",
                        Set.of("Ae2LtTimeWheelCraftingCpuLogicMixin"),
                        List.of());
        var requester =
                new IntegrationSelection.Decision(
                        "merequester",
                        "1.0",
                        "requester-screen",
                        "selected",
                        Set.of("MERequesterScreenMixin"),
                        List.of());
        var actual =
                AdapterSmokePolicy.mergeSelected(
                        Map.of("merequester", requester), Map.of("ae2lt", timeWheel));
        assertEquals(requester, actual.get("merequester"));
        assertEquals(timeWheel, actual.get("ae2lt"));
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "1.21.1-neoforge", "lightningtech-cpu", "en_us", actual, true));
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.21.1-neoforge",
                                "lightningtech-cpu",
                                "en_us",
                                Map.of("merequester", requester),
                                true));
        var externalBridge =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "20.5.10",
                        "external-bridge-20.5",
                        "selected",
                        Set.of("NeoEcoCoreBindingMixin"),
                        List.of());
        assertDoesNotThrow(
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-cpu",
                                "en_us",
                                Map.of("neoecoae", externalBridge),
                                true));
        var presentationOnly =
                new IntegrationSelection.Decision(
                        "neoecoae",
                        "20.5.10",
                        "external-cpu",
                        "selected",
                        Set.of("NeoEcoStatusCpuMixin"),
                        List.of());
        assertThrows(
                IllegalStateException.class,
                () ->
                        AdapterSmokePolicy.verify(
                                "1.20.1-forge",
                                "neoeco-cpu",
                                "en_us",
                                Map.of("neoecoae", presentationOnly),
                                true));
    }

    @Test
    void everyTrinityLeafRequiresItsNativeWorkerAndSelectedAdapter() {
        var nativeCpu = snapshot("appeng.me.cluster.implementations.CraftingCPUCluster");
        var trinityCpu =
                snapshot(
                        "com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu");
        var selected =
                new IntegrationSelection.Decision(
                        "data_energistics",
                        "3.3.5",
                        "trinity-3-3-5",
                        "selected",
                        Set.of("TrinityCpuLogicMixin"),
                        List.of());
        var current =
                new IntegrationSelection.Decision(
                        "data_energistics",
                        "3.4.7",
                        "trinity-3-4-7",
                        "selected",
                        Set.of("TrinityCpuLogicMixin"),
                        List.of());
        var wrong =
                new IntegrationSelection.Decision(
                        "data_energistics",
                        "3.4.7",
                        "trinity-3-3-5",
                        "selected",
                        Set.of("TrinityCpuLogicMixin"),
                        List.of());
        for (var scenario :
                List.of(
                        "data-energistics-trinity-cpu",
                        "data-energistics-trinity-counted-cpu",
                        "data-energistics-trinity-cancel-cpu",
                        "data-energistics-trinity-global-option-cpu",
                        "data-energistics-trinity-provider-cpu",
                        "data-energistics-trinity-admission-cpu",
                        "data-energistics-trinity-reload-cpu")) {
            assertThrows(
                    IllegalStateException.class,
                    () -> AdapterSmokePolicy.verifyCpu("1.21.1-neoforge", scenario, nativeCpu),
                    scenario);
            assertDoesNotThrow(
                    () -> AdapterSmokePolicy.verifyCpu("1.21.1-neoforge", scenario, trinityCpu),
                    scenario);
            assertThrows(
                    IllegalStateException.class,
                    () -> AdapterSmokePolicy.verify("1.21.1-neoforge", scenario, "en_us", Map.of()),
                    scenario);
            assertDoesNotThrow(
                    () ->
                            AdapterSmokePolicy.verify(
                                    "1.21.1-neoforge",
                                    scenario,
                                    "en_us",
                                    Map.of("data_energistics", selected)),
                    scenario);
            assertDoesNotThrow(
                    () ->
                            AdapterSmokePolicy.verify(
                                    "1.21.1-neoforge",
                                    scenario,
                                    "en_us",
                                    Map.of("data_energistics", current)),
                    scenario);
            assertThrows(
                    IllegalStateException.class,
                    () ->
                            AdapterSmokePolicy.verify(
                                    "1.21.1-neoforge",
                                    scenario,
                                    "en_us",
                                    Map.of("data_energistics", wrong)),
                    scenario);
        }
    }
}
