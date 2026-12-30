package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IntegrationCatalogTest {
    @Test
    void retainedReleasedContractsSelectExactlyOneBundle() throws Exception {
        for (var fixture : List.of("forge-tree-summary", "tree-helper-forge", "tree-helper-neo", "tree-layout-forge", "tree-layout-neo",
                "neoeco-20.3.0", "neoeco-20.4.0", "neoeco-20.4.2", "neoeco-21.1.1", "neoeco-21.2.0-beta4", "neoeco-21.3.1", "neoeco-21.3.2", "neoeco-21.3.3", "aelis-1.1.4-forge",
                "aelis-1.2.1-neo")) {
            var contract = IntegrationFixture.load(fixture);
            var classes = contract.classes();
            var selection = selector(contract.target(), true, classes);
            var accepted = IntegrationCatalog.CANDIDATES.stream()
                    .filter(c -> c.dependency().equals(contract.dependency())).flatMap(c -> c.mixins().stream())
                    .distinct().filter(selection::shouldApply).collect(java.util.stream.Collectors.toSet());
            assertEquals(contract.variant(), selection.snapshot().get(contract.dependency()).variant(), fixture);
            assertEquals(expectedBundle(contract.variant()), accepted, fixture);
            if (contract.dependency().equals("thunderbolt")) {
                var hook = "ThunderboltTreeSummaryMixin";
                assertTrue(selector(contract.target(), false, classes).shouldApply(hook));
                assertFalse(selector("1.21.1-neoforge", true, classes).shouldApply(hook));
                for (var owner : classes.keySet()) {
                    var missing = new HashMap<>(classes);
                    missing.remove(owner);
                    assertFalse(selector(contract.target(), true, missing).shouldApply(hook), owner);
                }
            }
            if (contract.dependency().equals("appliedenhancements")) {
                var candidate = IntegrationCatalog.CANDIDATES.stream()
                        .filter(c -> c.variant().equals(contract.variant())).findFirst().orElseThrow();
                for (var member : candidate.contract()) {
                    var broken = new HashMap<>(classes);
                    var data = new HashMap<>(classes.get(member.owner()).members());
                    data.remove(member.member());
                    broken.put(member.owner(), new IntegrationContract.ClassInfo(null, data));
                    assertFalse(selector(contract.target(), true, broken).shouldApply("AelisPlanScreenMixin"), member.toString());
                }
                assertFalse(selector(contract.target(), false, classes).shouldApply("AelisPlanScreenMixin"));
                var other = contract.target().equals("1.20.1-forge") ? "1.21.1-neoforge" : "1.20.1-forge";
                assertFalse(selector(other, true, classes).shouldApply("AelisPlanLayoutMixin"));
                assertFalse(selector(contract.target(), true, Map.of()).shouldApply("AelisPlanLayoutMixin"));
            }
        }
    }

    @Test
    void externalNeoEcoContractIsRecordedOnForgeWithoutActivatingLegacyMixins() {
        var shim = "cn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat";
        var classes = Map.of(shim, new IntegrationContract.ClassInfo("java/lang/Object", Map.of(
                "method:remainingMillis", List.of("(Lcn/dancingsnow/neoecoae/crafting/execution/ECOCraftingCPU;)"
                        + "Ljava/util/OptionalDouble;"))));
        var moved = Map.of(shim, new IntegrationContract.ClassInfo("java/lang/Object", Map.of(
                "method:remainingMillis", List.of("(Lcn/dancingsnow/neoecoae/grid/crafting/execution/cpu/"
                        + "ECOCraftingCPU;)Ljava/util/OptionalDouble;"))));
        assertTrue(selector("1.20.1-forge", true, moved).shouldApply("NeoEcoStatusPageMixin"));
        var forge = selector("1.20.1-forge", false, classes);
        assertFalse(forge.shouldApply("ECOCraftingCpuLogicMixin"));
        assertEquals("external-cpu", forge.snapshot().get("neoecoae").variant());
        assertTrue(forge.shouldApply("NeoEcoStatusPageMixin"));
        assertFalse(forge.shouldApply("NeoEcoLongBatchDispatchMixin"));
        var neoforge = selector("1.21.1-neoforge", true, classes);
        assertFalse(neoforge.shouldApply("NeoEcoStatusPageMixin"));
        assertFalse(neoforge.shouldApply("ECOCraftingCpuLogicMixin"));
        assertEquals("no_compatible_variant", neoforge.snapshot().get("neoecoae").reason());
    }

    @Test
    void singletonBoundariesAndMissingFamiliesDoNotDisableCoreHooks() {
        for (var target : List.of("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")) {
            for (boolean client : List.of(true, false)) {
                var present = new HashMap<String, IntegrationContract.ClassInfo>();
                for (var candidate : IntegrationCatalog.CANDIDATES) {
                    if (candidate.contract().size() == 1 && candidate.contract().get(0).member().isEmpty()) {
                        present.put(candidate.contract().get(0).owner(), new IntegrationContract.ClassInfo(null, Map.of()));
                    }
                }
                var selection = selector(target, client, present);
                assertEquals(!target.equals("1.20.1-fabric"), selection.shouldApply("AdvancedCraftingCpuLogicMixin"));
                assertEquals(!target.equals("1.20.1-fabric"), selection.shouldApply(
                        target.equals("1.20.1-forge") ? "AdvancedCpuEstimate1201Mixin"
                                : target.equals("1.21.1-neoforge") ? "AdvancedCpuEstimate1211Mixin"
                                : "AdvancedCpuEstimate26Mixin"));
                assertEquals(target.equals("1.20.1-forge") || target.equals("1.21.1-neoforge"),
                        selection.shouldApply("Ae2LtTimeWheelCraftingCpuLogicMixin"));
                assertEquals(target.equals("1.20.1-forge") || target.equals("1.21.1-neoforge"),
                        selection.shouldApply("Ae2LtEstimateMixin"));
                for (var plan : List.of("LightningPlanScreenMixin", "LightningPlanTableMixin")) {
                    assertEquals(selection.shouldApply("Ae2LtEstimateMixin"), selection.shouldApply(plan));
                }
                assertTrue(selection.shouldApply("CraftConfirmTableRendererMixin"));
                assertEquals(client, selection.shouldApply("MERequesterScreenMixin"));
                assertFalse(selection.shouldApply("ECOCraftingCpuLogicMixin"));
                assertFalse(selection.shouldApply("CraftingTreeWidgetMixin"));
                assertFalse(selection.shouldApply("CraftingTreeNewWidgetMixin"));
                assertTrue(selection.shouldApply("CraftingCpuLogicMixin"));
            }
        }
    }

    private static IntegrationSelection selector(String target, boolean client,
            Map<String, IntegrationContract.ClassInfo> classes) {
        return new IntegrationSelection(IntegrationCatalog.CANDIDATES, target, client, id -> "fixture",
                c -> IntegrationContract.check(c.contract(), classes::get), d -> {});
    }

    private static Set<String> expectedBundle(String variant) {
        return switch (variant) {
            case "aelis-plan-114", "aelis-plan-121" -> Set.of("AelisPlanScreenMixin", "AelisPlanLayoutMixin");
            case "forge-tree-summary" -> Set.of("ThunderboltTreeSummaryMixin");
            case "tree-helper" -> Set.of("CraftingTreeWidgetMixin");
            case "tree-layout" -> Set.of("CraftingTreeNewWidgetMixin");
            case "pending-accounting" -> Set.of("ECOCraftingCpuLogicMixin", "NeoEcoEstimateMixin", "NeoEcoPendingDispatchMixin");
            case "batched-long" -> Set.of("ECOCraftingCpuLogicMixin", "NeoEcoEstimateMixin", "NeoEcoLongBatchDispatchMixin");
            case "grid-planner", "grid-long" -> Set.of("NeoEcoGridMixin", "NeoEcoGridAccessMixin", "NeoEcoLifecycleMixin", "NeoEcoDeliveryMixin");
            case "grid-lifecycle" -> Set.of("NeoEcoGridMixin", "NeoEcoGridAccessMixin", "NeoEcoLifecycleMixin", "NeoEcoDeliveryMixin",
                    "NeoEcoExactDeliveryMixin");
            case "execution-lifecycle" -> Set.of("NeoEcoGridMixin", "NeoEcoExecutionAccessMixin",
                    "NeoEcoExecutionLifecycleMixin", "NeoEcoExecutionDeliveryMixin");
            case "batched-int" -> Set.of("NeoEcoGridMixin", "NeoEcoLegacyAccessMixin", "NeoEcoIntBatchDispatchMixin");
            default -> throw new AssertionError(variant);
        };
    }
}
