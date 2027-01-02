package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

class CoreFixtureUpdateTest {
    @Test
    void readsCurrentCoreStateAfterApplyingTheUpdate() throws Exception {
        var node = new ClassNode();
        try (var input =
                StandardCraftFixture.class.getResourceAsStream(
                        "/com/ctux/ae2craftingtime/testdriver/StandardCraftFixture.class")) {
            new ClassReader(input).accept(node, 0);
        }
        var method =
                node.methods.stream()
                        .filter(candidate -> candidate.name.equals("updateCoreServerFeature"))
                        .findFirst()
                        .orElseThrow();
        var calls = new ArrayList<String>();
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && call.owner.equals("com/ctux/ae2craftingtime/mc1201/ServerOptionsRuntime")) {
                calls.add(call.name);
            }
        }
        assertEquals(1, calls.stream().filter("coreMessage"::equals).count());
        assertTrue(
                calls.indexOf("enabled") > calls.indexOf("coreMessage"),
                "The fixture must inspect the replacement server config after Core accepts the update");
        assertTrue(
                !calls.contains("current"),
                "A cached config cannot prove that Core accepted an update");
    }
}
