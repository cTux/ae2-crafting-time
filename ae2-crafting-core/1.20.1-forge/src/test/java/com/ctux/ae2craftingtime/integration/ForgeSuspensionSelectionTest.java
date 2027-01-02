package com.ctux.ae2craftingtime.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ForgeSuspensionSelectionTest {
    @Test
    void onlyApprovedHashesSelectTheirOwnCapability() {
        var advanced = ForgeSuspensionSelection.ADVANCED;
        var eco = ForgeSuspensionSelection.ECO;
        var lightning = ForgeSuspensionSelection.LIGHTNING;
        assertEquals(2, eco.hashes().size());
        for (var adapter : java.util.List.of(advanced, eco, lightning)) {
            assertFalse(adapter.accepts(null));
            assertFalse(adapter.accepts("0".repeat(128)));
            for (var hash : adapter.hashes()) {
                assertTrue(adapter.accepts(hash));
                assertEquals(128, hash.length());
                for (var other : java.util.List.of(advanced, eco, lightning))
                    if (other != adapter) assertFalse(other.accepts(hash));
            }
        }
    }

    @Test
    void inspectPublishedArtifactsWhenProvided() throws Exception {
        var source = System.getenv("AE2CT_SUSPENSION_JARS");
        org.junit.jupiter.api.Assumptions.assumeTrue(source != null);
        var root = Path.of(source);
        assertTrue(
                ForgeSuspensionSelection.matches(
                        ForgeSuspensionSelection.ADVANCED,
                        root.resolve("AdvancedAE-1.3.6-1.20.1.jar")));
        assertTrue(
                ForgeSuspensionSelection.matches(
                        ForgeSuspensionSelection.LIGHTNING,
                        root.resolve("ae2lt-forge-1.20.1-2.1.0-beta.4.jar")));
        for (String version : java.util.List.of("20.3.0", "20.4.2"))
            assertTrue(
                    ForgeSuspensionSelection.matches(
                            ForgeSuspensionSelection.ECO,
                            root.resolve("neoecoae-" + version + ".jar")));
        assertFalse(
                ForgeSuspensionSelection.matches(
                        ForgeSuspensionSelection.ECO, root.resolve("AdvancedAE-1.3.6-1.20.1.jar")));
    }
}
