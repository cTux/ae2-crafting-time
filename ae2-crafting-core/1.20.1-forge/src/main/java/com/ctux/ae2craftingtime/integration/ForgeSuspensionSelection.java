package com.ctux.ae2craftingtime.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;

/**
 * Read the original Forge artifact before transformation. A repack must be qualified separately.
 */
public final class ForgeSuspensionSelection {
    public record Adapter(
            String mod,
            String mixin,
            String cpu,
            String logic,
            String slot,
            String field,
            String menuMixin,
            Set<String> hashes) {
        boolean accepts(String sha512) {
            return sha512 != null && hashes.contains(sha512);
        }
    }

    static final Adapter ADVANCED =
            new Adapter(
                    "advanced_ae",
                    "AdvancedCraftingSuspensionLogicMixin",
                    "net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU",
                    "net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic",
                    "advancedAE$advCpu",
                    "craftingLogic",
                    "net.pedroksl.advanced_ae.mixins.cpu.MixinCraftingCPUMenu",
                    Set.of(
                            "11a675245ce0d18428ceba4524a2e89e037d09d8a932ac5d50594b1a0d88920ff8d2dd4622b011c6f51454b211d5e33ca08450882bb6334c47bf693ccbd916ef"));
    static final Adapter ECO =
            new Adapter(
                    "neoecoae",
                    "NeoEcoCraftingSuspensionLogicMixin",
                    "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU",
                    "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPULogic",
                    "neoecoae$cpu",
                    "logic",
                    "cn.dancingsnow.neoecoae.mixins.CraftingCPUMenuMixin",
                    Set.of(
                            "07da3cad9b513470e72834e88fbe02a4d44f38e2a851bab25d047202f67245189dba04be69bc205dd08521984ac625b5e6aafbae4012e76c04dcdafc533c9f19",
                            "36ec97ef0d5b5226eaa58fa9e253a2fc24b8218207d12cd162ce913fb029be75bee8d2e4e352bbe64861c444e596bf50f5961b7c0bf028d86821544d2c2a1d8c"));
    static final Adapter LIGHTNING =
            new Adapter(
                    "ae2lt",
                    "LightningCraftingSuspensionLogicMixin",
                    "com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCPU",
                    "com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic",
                    "thunderbolt$timeWheelCpu",
                    "craftingLogic",
                    "com.moakiee.ae2lt.mixin.thunderbolt.TimeWheelCraftingCPUMenuMixin",
                    Set.of(
                            "d08720dce5b47ffc1df793c8eb0e0784dd23e67035e006e1091b3076f81fd49944bf7e0c0c2295028885d08075382fd1a950b23daa91a8406120b7c1b13e3834"));

    private static class Installed {
        static final java.util.List<Adapter> ACTIVE =
                java.util.stream.Stream.of(ADVANCED, ECO, LIGHTNING)
                        .filter(ForgeSuspensionSelection::inspect)
                        .toList();
    }

    public static java.util.List<Adapter> active() {
        return Installed.ACTIVE;
    }

    static boolean any() {
        return !active().isEmpty();
    }

    static boolean applies(String mixin, String target) {
        return active().stream().anyMatch(a -> a.mixin.equals(mixin) && a.logic.equals(target));
    }

    private static boolean inspect(Adapter adapter) {
        var file = FMLLoader.getLoadingModList().getModFileById(adapter.mod);
        if (file == null) return false;
        var logger = LoggerFactory.getLogger("ae2craftingcore/suspension");
        try {
            boolean accepted = matches(adapter, file.getFile().getFilePath());
            logger.info("dependency={} capability=suspension selected={}", adapter.mod, accepted);
            return accepted;
        } catch (Exception failure) {
            logger.warn("Cannot verify {} suspension contract", adapter.mod, failure);
            return false;
        }
    }

    static boolean matches(Adapter adapter, Path jar) throws Exception {
        var digest = MessageDigest.getInstance("SHA-512");
        try (var input = new java.security.DigestInputStream(Files.newInputStream(jar), digest)) {
            input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        if (!adapter.accepts(HexFormat.of().formatHex(digest.digest()))) return false;
        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
            var cpu = members(zip, adapter.cpu);
            var menu = members(zip, adapter.menuMixin);
            var logic = members(zip, adapter.logic);
            if (!has(cpu, "field:" + adapter.field, descriptor(adapter.logic))
                    || !has(menu, "field:" + adapter.slot, descriptor(adapter.cpu))
                    || !has(logic, "method:hasJob", "()Z")
                    || !has(
                            logic,
                            "method:getLastLink",
                            "()Lappeng/api/networking/crafting/ICraftingLink;")
                    || !logic.containsKey("method:tickCraftingLogic")) return false;
            if (adapter == ADVANCED)
                return has(logic, "method:writeToNBT", "(Lnet/minecraft/nbt/CompoundTag;)V")
                        && has(logic, "method:readFromNBT", "(Lnet/minecraft/nbt/CompoundTag;)V")
                        && logic.containsKey("method:executeCrafting");
            String flag = adapter == ECO ? "JobUserPaused" : "JobSuspended";
            return has(logic, "method:is" + flag, "()Z")
                    && has(logic, "method:set" + flag, "(Z)V")
                    && logic.containsKey(
                            adapter == ECO
                                    ? "method:executeCrafting"
                                    : "method:executeCraftingBudgeted");
        }
    }

    private static Map<String, java.util.List<String>> members(
            java.util.zip.ZipFile zip, String name) throws java.io.IOException {
        var node = new ClassNode();
        try (var input = zip.getInputStream(zip.getEntry(name.replace('.', '/') + ".class"))) {
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE);
        }
        return IntegrationBytecode.describe(node).members();
    }

    private static boolean has(
            Map<String, java.util.List<String>> members, String key, String descriptor) {
        return members.getOrDefault(key, java.util.List.of()).contains(descriptor);
    }

    private static String descriptor(String name) {
        return "L" + name.replace('.', '/') + ";";
    }

    private ForgeSuspensionSelection() {}
}
