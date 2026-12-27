package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CoreIntegrationCatalogTest {
    @Test
    void thunderboltDispatchMatchesOnlyTheExecutingJobAndUnwindsNestedFailures() {
        var job = java.util.UUID.randomUUID();
        var nested = java.util.UUID.randomUUID();
        assertEquals(null, ThunderboltDispatch.owner(job));
        assertEquals(7, new ThunderboltDispatch(job, "outer").execute(() -> {
            assertEquals(null, ThunderboltDispatch.owner(null));
            assertEquals(null, ThunderboltDispatch.owner(nested));
            assertThrows(IllegalStateException.class, () -> new ThunderboltDispatch(nested, "inner").execute(() -> {
                assertEquals("inner", ThunderboltDispatch.owner(nested));
                assertEquals(null, ThunderboltDispatch.owner(job));
                throw new IllegalStateException();
            }));
            assertEquals("outer", ThunderboltDispatch.owner(job));
            return 7;
        }));
        assertEquals(null, ThunderboltDispatch.owner(job));
    }

    @Test
    void onlyReviewedExternalBindingsProceedToBytecodeInspection() {
        for (var version : List.of("20.5.9", "20.5.10", "20.5.11", "20.5.12", "20.5.13"))
            assertTrue(CoreIntegrationCatalog.hasReviewedNeoEcoBinding(version));
        assertFalse(CoreIntegrationCatalog.hasReviewedNeoEcoBinding(null));
        assertFalse(CoreIntegrationCatalog.hasReviewedNeoEcoBinding("20.5.14"));
        assertFalse(CoreIntegrationCatalog.hasReviewedNeoEcoBinding("20.4.2"));
    }

    @Test
    void unknownAdvancedCpuVariantFailsClosed() {
        var unknown = new IntegrationSelection.Candidate("advanced_ae", "advanced-cpu-unknown",
                Set.of("1.20.1-forge"), false, Set.of("AdvancedCraftingCpuLogicMixin"), List.of());
        assertThrows(IllegalArgumentException.class, () -> CoreIntegrationCatalog.guardExecutionAbi(unknown));
    }

    @Test
    void unrelatedDataCandidateKeepsItsOwnContract() {
        var own = new IntegrationContract.Member("example/Addon", "method:run", "\\Q()V\\E");
        var candidate = new IntegrationSelection.Candidate("example", "plain", Set.of("1.20.1-forge"),
                false, Set.of("ExampleMixin"), List.of(own));
        assertEquals(List.of(own), CoreIntegrationCatalog.guardExecutionAbi(candidate).contract());
    }

    @Test
    void everyAdvancedCpuSaveVariantRequiresItsNativeReadAndWriteAbi() {
        for (var variant : List.of("advanced-cpu-1201", "advanced-cpu-1211", "advanced-cpu-26")) {
            var candidate = new IntegrationSelection.Candidate("advanced_ae", variant,
                    Set.of("1.20.1-forge"), false, Set.of("AdvancedCraftingCpuLogicMixin"), List.of());
            var guarded = CoreIntegrationCatalog.guardExecutionAbi(candidate);
            for (var member : List.of("method:readFromNBT", "method:writeToNBT")) {
                assertTrue(guarded.contract().stream().anyMatch(value -> value.member().equals(member)), variant);
            }
        }
    }

    @Test
    void timeAndCoreShareTheSameOrderedDataAdapterDefinitions() {
        var shared = IntegrationDataCatalog.CANDIDATES;
        var time = IntegrationCatalog.CANDIDATES.subList(6, 6 + shared.size());
        for (int i = 0; i < shared.size(); i++) {
            var data = shared.get(i);
            var adapter = time.get(i);
            assertEquals(data.variant(), adapter.variant());
            assertEquals(data.dependency(), adapter.dependency());
            assertEquals(data.targets(), adapter.targets());
            assertEquals(data.contract(), adapter.contract());
            var expected = new java.util.HashSet<>(data.mixins());
            if (data.dependency().equals("ae2lt")) {
                expected.add("LightningPlanScreenMixin");
                expected.add("LightningPlanTableMixin");
            }
            assertEquals(expected, adapter.mixins());
        }
        assertTrue(IntegrationDataCatalog.CANDIDATES.stream().noneMatch(IntegrationSelection.Candidate::clientOnly));
    }

    @Test
    void coreSelectionContainsOnlyDataHooksAndOrdersExternalNeoEcoFirst() {
        assertTrue(CoreIntegrationCatalog.CANDIDATES.stream().noneMatch(IntegrationSelection.Candidate::clientOnly));
        var mixins = CoreIntegrationCatalog.CANDIDATES.stream()
                .flatMap(candidate -> candidate.mixins().stream()).collect(java.util.stream.Collectors.toSet());
        assertFalse(mixins.stream().anyMatch(name -> name.contains("Screen") || name.contains("StatusPage")));
        assertTrue(mixins.contains("NeoEcoCoreBindingMixin"));
        assertFalse(mixins.contains("NeoEcoStatusCpuMixin"));
        assertEquals("external-bridge-20.5", CoreIntegrationCatalog.CANDIDATES.stream()
                .filter(candidate -> candidate.dependency().equals("neoecoae"))
                .findFirst().orElseThrow().variant());
    }

    @Test
    void absentAndIncompatibleDataContractsStaySeparate() {
        var reports = new ArrayList<IntegrationSelection.Decision>();
        var selection = new IntegrationSelection(CoreIntegrationCatalog.CANDIDATES, "1.20.1-forge", false,
                dependency -> dependency.equals("neoecoae") ? "20.5.9" : null,
                candidate -> candidate.variant().equals("external-bridge-20.5") ?
                        "missing_resolver" : "missing_legacy_cpu_contract",
                reports::add);
        assertFalse(selection.shouldApply("NeoEcoCoreBindingMixin"));
        assertFalse(selection.shouldApply("NeoEcoPendingDispatchMixin"));
        var rejected = selection.snapshot().get("neoecoae");
        assertEquals("no_compatible_variant", rejected.reason());
        assertTrue(rejected.rejected().stream().anyMatch(value -> value.contains("missing_resolver")));
        assertEquals(Set.of(), rejected.mixins());
        assertFalse(selection.shouldApply("AdvancedCraftingCpuLogicMixin"));
        assertEquals("absent", selection.snapshot().get("advanced_ae").reason());
    }

    @Test
    void retainedNeoEcoDataContractsSelectWithoutPresentationMixins() throws Exception {
        for (var fixture : List.of("neoeco-20.3.0", "neoeco-20.4.0", "neoeco-20.4.2", "neoeco-21.1.1", "neoeco-21.2.0-beta4", "neoeco-21.3.1", "neoeco-21.3.2")) {
            try (var input = getClass().getResourceAsStream("/integration-contracts/" + fixture + ".tsv")) {
                var lines = new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
                var identity = lines.get(0).substring(2).split("\t");
                var members = new HashMap<String, Map<String, List<String>>>();
                for (var line : lines) {
                    if (line.startsWith("#")) continue;
                    var row = line.split("\t");
                    if (row[1].equals("class")) members.put(row[0], new HashMap<>());
                    else members.get(row[0]).computeIfAbsent(row[1], key -> new ArrayList<>()).add(row[2]);
                }
                var classes = new HashMap<String, IntegrationContract.ClassInfo>();
                members.forEach((owner, values) -> classes.put(owner,
                        new IntegrationContract.ClassInfo("java/lang/Object", values)));
                if (identity[2].equals("execution-lifecycle")) {
                    var target = "26.1.2-neoforge";
                    var selected = new IntegrationSelection(CoreIntegrationCatalog.CANDIDATES, target, false,
                            id -> "26.3.2", c -> IntegrationContract.check(c.contract(), classes::get), ignored -> {});
                    assertTrue(selected.shouldApply("NeoEcoGridMixin",
                            "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic"));
                    assertFalse(selected.shouldApply("NeoEcoGridMixin",
                            "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic"));
                    assertEquals(identity[2], selected.snapshot().get("neoecoae").variant());
                    var changed = new HashMap<>(classes);
                    changed.remove("cn/dancingsnow/neoecoae/crafting/execution/ECOCraftingOutputDelivery");
                    for (String version : new String[]{null, "unknown"}) {
                        var skipped = new IntegrationSelection(CoreIntegrationCatalog.CANDIDATES, target, false,
                                id -> version, c -> IntegrationContract.check(c.contract(), changed::get), ignored -> {});
                        for (var mixin : selected.snapshot().get("neoecoae").mixins())
                            assertFalse(skipped.shouldApply(mixin));
                    }
                }
                var selector = new IntegrationSelection(CoreIntegrationCatalog.CANDIDATES, identity[0], false,
                        id -> "fixture", candidate -> IntegrationContract.check(candidate.contract(), classes::get),
                        ignored -> { });
                assertTrue(selector.shouldApply("NativeMixin", "other"));
                assertFalse(selector.shouldApply("NeoEcoGridMixin", "other"));
                assertEquals(identity[2].equals("batched-int"), selector.shouldApply("NeoEcoGridMixin",
                        "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic"), fixture);
                assertEquals(identity[2].equals("execution-lifecycle"), selector.shouldApply("NeoEcoGridMixin",
                        "cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPULogic"), fixture);
                assertEquals(identity[2].startsWith("grid-"), selector.shouldApply("NeoEcoGridMixin",
                        "cn.dancingsnow.neoecoae.grid.crafting.execution.cpu.ECOCraftingCPULogic"), fixture);
                if (identity[2].equals("batched-int")) {
                    assertTrue(selector.shouldApply("NeoEcoGridMixin"));
                    assertTrue(selector.shouldApply("NeoEcoLegacyAccessMixin"));
                    assertTrue(selector.shouldApply("NeoEcoIntBatchDispatchMixin"));
                    assertFalse(selector.shouldApply("NeoEcoEstimateMixin"));
                    assertFalse(selector.shouldApply("ECOCraftingCpuLogicMixin"));
                    assertEquals(identity[2], selector.snapshot().get("neoecoae").variant());
                    continue;
                }
                if (identity[2].equals("execution-lifecycle")) {
                    assertTrue(selector.shouldApply("NeoEcoGridMixin"));
                    assertTrue(selector.shouldApply("NeoEcoExecutionAccessMixin"));
                    assertTrue(selector.shouldApply("NeoEcoExecutionDeliveryMixin"));
                    assertTrue(selector.shouldApply("NeoEcoExecutionLifecycleMixin"));
                    assertFalse(selector.shouldApply("NeoEcoGridAccessMixin"));
                    assertFalse(selector.shouldApply("ECOCraftingCpuLogicMixin"));
                    assertEquals(identity[2], selector.snapshot().get("neoecoae").variant());
                    continue;
                }
                boolean grid = identity[2].startsWith("grid-");
                assertTrue(selector.shouldApply(grid ? "NeoEcoGridMixin" : "ECOCraftingCpuLogicMixin"), fixture);
                assertEquals(identity[2], selector.snapshot().get("neoecoae").variant(), fixture);
                assertFalse(selector.snapshot().get("neoecoae").mixins().contains("NeoEcoStatusPageMixin"), fixture);
                var selected = CoreIntegrationCatalog.CANDIDATES.stream()
                        .filter(candidate -> candidate.dependency().equals("neoecoae")
                                && candidate.variant().equals(identity[2])).findFirst().orElseThrow();
                if (grid) {
                    assertFalse(selector.shouldApply("ECOCraftingCpuLogicMixin"));
                    assertTrue(selector.shouldApply("NeoEcoDeliveryMixin"));
                    assertEquals(identity[2].equals("grid-lifecycle"), selector.shouldApply("NeoEcoExactDeliveryMixin"));
                    assertTrue(selector.shouldApply("NeoEcoLifecycleMixin"));
                    continue;
                }
                var missingCpu = new HashMap<>(classes);
                missingCpu.remove("cn/dancingsnow/neoecoae/api/me/ECOCraftingCPU");
                assertEquals("missing:cn/dancingsnow/neoecoae/api/me/ECOCraftingCPU#method:getGrid",
                        IntegrationContract.check(selected.contract(), missingCpu::get), fixture);
            }
        }
    }

    @Test
    void executionAndRecoveryMembersAreRequiredBeforeSelectingCustomCpuMixins() {
        for (var target : List.of("1.20.1-forge", "1.21.1-neoforge", "26.1.2-neoforge")) {
            for (var dependency : List.of("advanced_ae", "ae2lt")) {
                var candidates = CoreIntegrationCatalog.CANDIDATES.stream()
                        .filter(candidate -> candidate.dependency().equals(dependency) &&
                                candidate.targets().contains(target)).toList();
                if (candidates.isEmpty()) continue;
                var candidate = candidates.get(0);
                var removed = dependency.equals("advanced_ae") ? "method:executeCrafting" :
                        "method:restoreJobFromNBT";
                assertTrue(candidate.contract().stream().anyMatch(member -> member.member().equals(removed)),
                        target + "/" + dependency);
                assertTrue(candidate.contract().stream().anyMatch(member -> member.member().equals("method:readFromNBT")),
                        target + "/" + dependency);
                assertTrue(candidate.contract().stream().anyMatch(member -> member.member().equals("method:writeToNBT")),
                        target + "/" + dependency);
                var members = new HashMap<String, Map<String, List<String>>>();
                for (var member : candidate.contract()) {
                    var owner = members.computeIfAbsent(member.owner(), key -> new HashMap<>());
                    if (!member.member().isEmpty()) {
                        var pattern = member.descriptorPattern();
                        assertTrue(pattern.startsWith("\\Q") && pattern.endsWith("\\E"));
                        owner.computeIfAbsent(member.member(), key -> new ArrayList<>())
                                .add(pattern.substring(2, pattern.length() - 2));
                    }
                }
                var classes = new HashMap<String, IntegrationContract.ClassInfo>();
                members.forEach((owner, values) -> classes.put(owner,
                        new IntegrationContract.ClassInfo("java/lang/Object", values)));
                assertEquals(null, IntegrationContract.check(candidate.contract(), classes::get));
                var erased = new HashMap<>(classes);
                var owner = candidate.contract().stream().filter(member -> member.member().equals(removed))
                        .findFirst().orElseThrow().owner();
                var remaining = new HashMap<>(erased.get(owner).members());
                remaining.remove(removed);
                erased.put(owner, new IntegrationContract.ClassInfo("java/lang/Object", remaining));
                var selection = new IntegrationSelection(List.of(candidate), target, false, id -> "fixture",
                        value -> IntegrationContract.check(value.contract(), erased::get), ignored -> { });
                assertFalse(selection.shouldApply(candidate.mixins().iterator().next()));
                assertEquals("no_compatible_variant", selection.snapshot().get(dependency).reason());
            }
        }
    }
}
