package com.ctux.ae2craftingtime.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

class AdvancedAeIntegrationBoundaryTest {
    private static final String PACKAGE = "com/ctux/ae2craftingtime/mc1201/";

    @Test
    void eachProfilerOperationReportsItsOwnAdvancedAeCapability() throws IOException {
        var adapter = new ClassNode();
        try (var input =
                getClass()
                        .getResourceAsStream(
                                "/" + PACKAGE + "mixin/AdvancedCraftingCpuLogicMixin.class")) {
            if (IntegrationPlatform.TARGET.equals("1.20.1-fabric")) {
                assertNull(input);
                return;
            }
            assertNotNull(input);
            new ClassReader(input)
                    .accept(adapter, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }

        var expected =
                Map.of(
                        "startJob", "cpu-submit",
                        "start", "cpu-dispatch",
                        "complete", "cpu-output",
                        "finishJob", "cpu-finish",
                        "updateCapacity", "cpu-capacity");
        var observed = new HashMap<String, String>();
        for (var method : adapter.methods) {
            String operation = null;
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call)) continue;
                if (call.owner.equals(PACKAGE + "ProfilerBridge")
                        && expected.containsKey(call.name)) {
                    operation = call.name;
                }
                if (call.owner.equals(PACKAGE + "IntegrationLog") && call.name.equals("cpu")) {
                    assertNotNull(operation, method.name);
                    var capability = (LdcInsnNode) call.getPrevious();
                    var addon = (LdcInsnNode) capability.getPrevious();
                    assertEquals("advanced_ae", addon.cst, method.name);
                    assertNull(observed.put(operation, (String) capability.cst), method.name);
                }
            }
        }
        assertEquals(expected, observed);
    }
}
