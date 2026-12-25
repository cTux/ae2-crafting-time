package com.ctux.ae2craftingtime.integration;

import com.ctux.ae2craftingtime.core.CoreIntegrationCatalog;
import com.ctux.ae2craftingtime.core.IntegrationContract;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.launch.MixinInitialisationError;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/** Early data-only selector; never loads an optional class to inspect its ABI. */
public final class CoreIntegrationMixinPlugin implements IMixinConfigPlugin {
    private static final boolean NEOECO_BRIDGE_CONTRACT = selectNeoEcoBridge();
    private static final IntegrationSelection SELECTION = new IntegrationSelection(
            CoreIntegrationCatalog.CANDIDATES, IntegrationPlatform.TARGET, IntegrationPlatform.isClient(),
            IntegrationPlatform::version,
            candidate -> {
                if (candidate.variant().equals("external-bridge-20.5") && !NEOECO_BRIDGE_CONTRACT)
                    return "Binding.resolve guard/API changed or unsupported version";
                return IntegrationContract.check(candidate.contract(), CoreIntegrationMixinPlugin::bytecode);
            },
            decision -> {
                var logger = LoggerFactory.getLogger("ae2craftingcore/integrations");
                var message = "dependency={} version={} adapter={} reason={} rejected={} (selection only)";
                if (decision.reason().equals("no_compatible_variant"))
                    logger.warn(message + " lost_capability=optional_cpu_profiling_and_recovery",
                            decision.dependency(), decision.installedVersion(), decision.variant(),
                            decision.reason(), decision.rejected());
                else
                    logger.info(message, decision.dependency(), decision.installedVersion(), decision.variant(),
                            decision.reason(), decision.rejected());
            });

    public static Map<String, IntegrationSelection.Decision> snapshot() { return SELECTION.snapshot(); }

    /** One sanitized diagnostic translation for both live selection and a driver-only ABI projection. */
    public static void reportDiagnosticDecision(com.ctux.ae2craftingtime.core.DebugEvent.Side side,
            IntegrationSelection.Decision decision, boolean projection) {
        com.ctux.ae2craftingtime.core.DebugIntegrationDecision.report(side, decision, projection);
    }


    private static boolean selectNeoEcoBridge() {
        if (!IntegrationPlatform.TARGET.equals("1.20.1-forge")) return false;
        var version = IntegrationPlatform.version("neoecoae");
        if (!CoreIntegrationCatalog.hasReviewedNeoEcoBinding(version)) return false;
        var owner = "cn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat$Binding";
        try (var input = MixinService.getService().getResourceAsStream(owner + ".class")) {
            if (input == null) return false;
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            var methods = node.methods.stream().filter(method -> method.name.equals("resolve") &&
                    method.desc.equals("()Lcn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat$Methods;"))
                    .toList();
            if (methods.size() != 1) return false;
            var instructions = methods.get(0).instructions;
            int guard = 0;
            int api = 0;
            for (var instruction : instructions) {
                if (instruction instanceof LdcInsnNode constant) {
                    if ("ae2craftingtime".equals(constant.cst)) guard++;
                    if ("com.ctux.ae2craftingtime.api.ExternalCpuProfiling".equals(constant.cst)) api++;
                }
            }
            int calls = 0;
            boolean directGuard = false;
            for (var instruction : instructions)
                if (instruction instanceof MethodInsnNode method && method.owner.equals("net/minecraftforge/fml/ModList")
                        && method.name.equals("isLoaded") && method.desc.equals("(Ljava/lang/String;)Z")) {
                    calls++;
                    directGuard |= method.getPrevious() instanceof LdcInsnNode constant &&
                            "ae2craftingtime".equals(constant.cst);
                }
            boolean selected = guard == 1 && api == 1 && calls == 1 && directGuard;
            LoggerFactory.getLogger("ae2craftingcore/integrations").info(
                    "dependency=neoecoae version={} adapter=external-bridge-20.5 reason={} rejected={}",
                    version, selected ? "selected" : "contract_mismatch", selected ? "[]" : "Binding.resolve guard/API changed");
            return selected;
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot inspect NeoEco external binding", failure);
        }
    }

    /** 26.1.7 writes cpus but reads cpuList and then reads each CPU from the root. */
    private static boolean selectAdvancedRestore26() {
        if (!IntegrationPlatform.TARGET.equals("26.1.2-neoforge") ||
                !"26.1.7".equals(IntegrationPlatform.version("advanced_ae"))) return false;
        var owner = "net/pedroksl/advanced_ae/common/cluster/AdvCraftingCPUCluster";
        try (var input = MixinService.getService().getResourceAsStream(owner + ".class")) {
            if (input == null) return false;
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            var read = node.methods.stream().filter(method -> method.name.equals("readFromNBT") &&
                    method.desc.equals("(Lnet/minecraft/world/level/storage/ValueInput;)V"))
                    .findFirst().orElse(null);
            var write = node.methods.stream().filter(method -> method.name.equals("writeToNBT") &&
                    method.desc.equals("(Lnet/minecraft/world/level/storage/ValueOutput;)V"))
                    .findFirst().orElse(null);
            if (read == null || write == null) return false;
            int wrongList = 0;
            int wrongChild = 0;
            int writtenList = 0;
            for (var instruction : read.instructions) {
                if (!(instruction instanceof MethodInsnNode call) ||
                        !call.owner.equals("net/minecraft/world/level/storage/ValueInput")) continue;
                if (call.name.equals("childrenListOrEmpty") &&
                        call.getPrevious() instanceof LdcInsnNode name && "cpuList".equals(name.cst)) wrongList++;
                if (call.name.equals("childOrEmpty") && call.getPrevious() instanceof LdcInsnNode name &&
                        "cpu".equals(name.cst) && name.getPrevious() instanceof VarInsnNode receiver &&
                        receiver.getOpcode() == Opcodes.ALOAD && receiver.var == 1) wrongChild++;
            }
            for (var instruction : write.instructions) {
                if (instruction instanceof MethodInsnNode call &&
                        call.owner.equals("net/minecraft/world/level/storage/ValueOutput") &&
                        call.name.equals("childrenList") && call.getPrevious() instanceof LdcInsnNode name &&
                        "cpus".equals(name.cst)) writtenList++;
            }
            boolean selected = wrongList == 1 && wrongChild == 1 && writtenList == 1;
            LoggerFactory.getLogger("ae2craftingcore/integrations").info(
                    "dependency=advanced_ae version=26.1.7 adapter=cpu-restore-26 reason={}",
                    selected ? "selected" : "bytecode_mismatch");
            return selected;
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot inspect AdvancedAE CPU persistence", failure);
        }
    }

    /** Raw class inspection is also used by the isolated split-Core test driver. */
    public static IntegrationContract.ClassInfo bytecode(String internalName) {
        try (var input = MixinService.getService().getResourceAsStream(internalName + ".class")) {
            if (input == null) return null;
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            var members = new HashMap<String, List<String>>();
            node.fields.forEach(field -> members.computeIfAbsent("field:" + field.name, key -> new ArrayList<>())
                    .add(field.desc));
            node.methods.forEach(method -> members.computeIfAbsent("method:" + method.name, key -> new ArrayList<>())
                    .add(method.desc));
            return new IntegrationContract.ClassInfo(node.superName, members);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot inspect adapter target " + internalName, failure);
        }
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (!ProviderOverwriteSelection.applies(mixin)) return false;
        if (mixin.endsWith(".AdvancedCpuRestore26Mixin"))
            return SELECTION.shouldApply("AdvancedCraftingCpuLogicMixin") && selectAdvancedRestore26();
        if (mixin.endsWith(".NeoEcoCoreBindingMixin"))
            return SELECTION.shouldApply("NeoEcoCoreBindingMixin") &&
                    IntegrationPlatform.version("ae2craftingtime") == null;
        try { return SELECTION.shouldApply(mixin.substring(mixin.lastIndexOf('.') + 1), target); }
        catch (RuntimeException failure) {
            throw new MixinInitialisationError("Cannot select Core integration for " + mixin, failure);
        }
    }
    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
