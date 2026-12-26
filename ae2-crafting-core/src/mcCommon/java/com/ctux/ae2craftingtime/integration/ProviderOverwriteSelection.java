package com.ctux.ae2craftingtime.integration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.service.MixinService;

/** Selects the provider observer from the actual ExpandedAE overwrite contract. */
public final class ProviderOverwriteSelection {
    private static final String OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;";
    private static final String OWNER = "lu/kolja/expandedae/mixin/patternprovider/MixinPatternProviderLogic";
    private static final String PUSH = "(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z";

    enum Variant { NATIVE, EXPANDED_1201, EXPANDED_1211, UNSUPPORTED_OVERWRITE }

    private static final class Current {
        private static final Variant VARIANT = detect();
    }

    public static boolean applies(String mixinClassName) {
        var name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        if (!name.equals("PatternProviderLogicMixin") &&
                !name.equals("ExpandedPatternProviderLogic1201Mixin") &&
                !name.equals("ExpandedPatternProviderLogic1211Mixin")) return true;
        return switch (Current.VARIANT) {
            case NATIVE -> name.equals("PatternProviderLogicMixin");
            case EXPANDED_1201 -> name.equals("ExpandedPatternProviderLogic1201Mixin");
            case EXPANDED_1211 -> name.equals("ExpandedPatternProviderLogic1211Mixin");
            case UNSUPPORTED_OVERWRITE -> false;
        };
    }

    private static Variant detect() {
        var target = IntegrationPlatform.TARGET;
        if (!target.equals("1.20.1-forge") && !target.equals("1.21.1-neoforge")) return Variant.NATIVE;
        var version = IntegrationPlatform.version("expandedae");
        if (version == null) return Variant.NATIVE;
        byte[] bytes;
        try (var input = MixinService.getService().getResourceAsStream(OWNER + ".class")) {
            bytes = input == null ? null : input.readAllBytes();
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot inspect ExpandedAE provider overwrite", failure);
        }
        var variant = select(target, bytes);
        if (variant == Variant.UNSUPPORTED_OVERWRITE)
            LoggerFactory.getLogger("ae2craftingcore/integrations").warn(
                    "dependency=expandedae version={} adapter=provider-observer reason=bytecode_mismatch " +
                            "lost_capability=provider_failure_reason_detail " +
                            "native_cpu_dispatch_accounting=retained action=review_ExpandedAE_provider_overwrite",
                    version);
        return variant;
    }

    /** Raw class inspection does not load or link an optional addon class. */
    static Variant select(String target, byte[] bytes) {
        if (!target.equals("1.20.1-forge") && !target.equals("1.21.1-neoforge") || bytes == null)
            return Variant.NATIVE;
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        var push = node.methods.stream().filter(method -> method.name.equals("pushPattern") &&
                method.desc.equals(PUSH)).findFirst().orElse(null);
        if (push == null || push.visibleAnnotations == null || push.visibleAnnotations.stream()
                .noneMatch(annotation -> annotation.desc.equals(OVERWRITE))) return Variant.NATIVE;
        var calls = java.util.stream.StreamSupport.stream(push.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast).toList();
        var helper = target.equals("1.20.1-forge") ? "patternprovider" : "pattern";
        var targetOwner = "lu/kolja/expandedae/helper/" + helper + "/PatternProviderTarget";
        var targetType = "L" + targetOwner + ";";
        if (count(calls, "appeng/api/networking/IManagedGridNode", "isActive", "()Z") != 1 ||
                count(calls, OWNER, "getCraftingLockedReason", "()Lappeng/api/config/LockCraftingMode;") != 1 ||
                count(calls, "appeng/api/implementations/blockentities/ICraftingMachine", "acceptsPlans", "()Z") != 1 ||
                count(calls, "appeng/api/implementations/blockentities/ICraftingMachine", "pushPattern",
                        "(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;Lnet/minecraft/core/Direction;)Z") != 1 ||
                count(calls, "java/util/ArrayList", "add", "(Ljava/lang/Object;)Z") != 1 ||
                count(calls, OWNER, "expandedae$adapterAcceptsAll",
                        "(" + targetType + "[Lappeng/api/stacks/KeyCounter;)Z") != 3 ||
                count(calls, targetOwner, "onlyHasPatternInput", "(Ljava/util/Set;)Z") != 1 ||
                count(calls, targetOwner, "containsPatternInput", "(Ljava/util/Set;)Z") != 1)
            return Variant.UNSUPPORTED_OVERWRITE;
        return target.equals("1.20.1-forge") ? Variant.EXPANDED_1201 : Variant.EXPANDED_1211;
    }

    private static long count(List<MethodInsnNode> calls, String owner, String name, String descriptor) {
        return calls.stream().filter(call -> call.owner.equals(owner) && call.name.equals(name) &&
                call.desc.equals(descriptor)).count();
    }

    private ProviderOverwriteSelection() { }
}
