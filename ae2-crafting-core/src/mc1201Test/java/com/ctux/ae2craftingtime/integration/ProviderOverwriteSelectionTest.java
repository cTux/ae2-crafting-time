package com.ctux.ae2craftingtime.integration;

import static com.ctux.ae2craftingtime.integration.ProviderOverwriteSelection.Variant.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.Opcodes;

class ProviderOverwriteSelectionTest {
    private static final String OWNER = "lu/kolja/expandedae/mixin/patternprovider/MixinPatternProviderLogic";

    @Test
    void selectsNativeBodyWhenAddonIsAbsentOrDoesNotOverwrite() {
        assertEquals(NATIVE, ProviderOverwriteSelection.select("1.20.1-forge", null));
        assertEquals(NATIVE, ProviderOverwriteSelection.select("1.20.1-forge", body(false, false, false)));
        assertEquals(NATIVE, ProviderOverwriteSelection.select("1.20.1-fabric", body(true, false, false)));
        assertEquals(NATIVE, ProviderOverwriteSelection.select("26.1.2-neoforge", body(true, false, false)));
    }

    @Test
    void matchesBothPinnedOverwriteCallShapesWithoutUsingVersionStrings() {
        assertEquals(EXPANDED_1201, ProviderOverwriteSelection.select("1.20.1-forge", body(true, false, false)));
        assertEquals(EXPANDED_1211, ProviderOverwriteSelection.select("1.21.1-neoforge", body(true, true, false)));
    }

    @Test
    void changedOverwriteRetainsCpuDispatchButSkipsProviderDetail() {
        assertEquals(UNSUPPORTED_OVERWRITE,
                ProviderOverwriteSelection.select("1.20.1-forge", body(true, false, true)));
        assertEquals(UNSUPPORTED_OVERWRITE,
                ProviderOverwriteSelection.select("1.21.1-neoforge", body(true, false, false)));
    }

    @Test
    void missingOrDuplicatedDispatchCallsDisableOnlyTheAffectedObserver() {
        for (boolean neo : new boolean[]{false, true}) {
            var target = neo ? "1.21.1-neoforge" : "1.20.1-forge";
            var original = body(true, neo, false);
            for (var name : java.util.List.of("isActive", "getCraftingLockedReason", "acceptsPlans",
                    "pushPattern", "add", "expandedae$adapterAcceptsAll", "onlyHasPatternInput", "containsPatternInput")) {
                for (boolean duplicate : new boolean[]{false, true}) {
                    var node = parse(original);
                    var instructions = node.methods.get(0).instructions;
                    var call = java.util.Arrays.stream(instructions.toArray())
                            .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast)
                            .filter(c -> c.name.equals(name)).findFirst().orElseThrow();
                    if (duplicate) instructions.insert(call, call.clone(java.util.Map.of()));
                    else instructions.remove(call);
                    assertEquals(UNSUPPORTED_OVERWRITE, ProviderOverwriteSelection.select(target, encode(node)),
                            target + " " + name + " duplicate=" + duplicate);
                }
            }
        }
    }

    @Test
    void anUnrelatedAnnotationOrOverloadDoesNotReplaceTheNativeObserver() {
        for (var change : java.util.List.of("name", "descriptor", "annotation")) {
            var node = parse(body(true, false, false));
            var method = node.methods.get(0);
            switch (change) {
                case "name" -> method.name = "other";
                case "descriptor" -> method.desc = "()Z";
                case "annotation" -> method.visibleAnnotations.get(0).desc = "Lexample/Other;";
            }
            assertEquals(NATIVE, ProviderOverwriteSelection.select("1.20.1-forge", encode(node)), change);
        }
    }

    private static ClassNode parse(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] encode(ClassNode node) {
        var writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] body(boolean overwrite, boolean neo, boolean changed) {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, OWNER, null, "java/lang/Object", null);
        var push = writer.visitMethod(Opcodes.ACC_PUBLIC, "pushPattern",
                "(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z", null, null);
        if (overwrite) push.visitAnnotation("Lorg/spongepowered/asm/mixin/Overwrite;", true).visitEnd();
        push.visitCode();
        call(push, Opcodes.INVOKEINTERFACE, "appeng/api/networking/IManagedGridNode", "isActive", "()Z");
        call(push, Opcodes.INVOKEVIRTUAL, OWNER, "getCraftingLockedReason",
                "()Lappeng/api/config/LockCraftingMode;");
        call(push, Opcodes.INVOKEINTERFACE, "appeng/api/implementations/blockentities/ICraftingMachine",
                "acceptsPlans", "()Z");
        call(push, Opcodes.INVOKEINTERFACE, "appeng/api/implementations/blockentities/ICraftingMachine",
                "pushPattern", "(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;" +
                        "Lnet/minecraft/core/Direction;)Z");
        call(push, Opcodes.INVOKEVIRTUAL, "java/util/ArrayList", "add", "(Ljava/lang/Object;)Z");
        var target = "Llu/kolja/expandedae/helper/" + (neo ? "pattern" : "patternprovider") +
                "/PatternProviderTarget;";
        for (int i = 0; i < (changed ? 2 : 3); i++)
            call(push, Opcodes.INVOKEVIRTUAL, OWNER, "expandedae$adapterAcceptsAll",
                    "(" + target + "[Lappeng/api/stacks/KeyCounter;)Z");
        call(push, Opcodes.INVOKEINTERFACE, target.substring(1, target.length() - 1),
                "onlyHasPatternInput", "(Ljava/util/Set;)Z");
        call(push, Opcodes.INVOKEINTERFACE, target.substring(1, target.length() - 1),
                "containsPatternInput", "(Ljava/util/Set;)Z");
        push.visitInsn(Opcodes.ICONST_0);
        push.visitInsn(Opcodes.IRETURN);
        push.visitMaxs(4, 3);
        push.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void call(org.objectweb.asm.MethodVisitor method, int opcode, String owner, String name,
            String descriptor) {
        method.visitMethodInsn(opcode, owner, name, descriptor, opcode == Opcodes.INVOKEINTERFACE);
    }
}
