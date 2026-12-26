package com.ctux.ae2craftingtime.core;

import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.regex.Pattern;

/** Data hooks owned by Core. Presentation adapters belong to Time. */
public final class CoreIntegrationCatalog {
    public static final List<IntegrationSelection.Candidate> CANDIDATES;

    static {
        var data = new ArrayList<IntegrationSelection.Candidate>();
        var binding = "cn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat$Binding";
        data.add(new IntegrationSelection.Candidate("neoecoae", "external-bridge-20.5",
                Set.of("1.20.1-forge"), false, Set.of("NeoEcoCoreBindingMixin"),
                List.of(new IntegrationContract.Member(binding, "method:resolve", Pattern.quote(
                        "()Lcn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat$Methods;")))));
        IntegrationDataCatalog.CANDIDATES.stream()
                .map(CoreIntegrationCatalog::guardExecutionAbi)
                .forEach(data::add);
        var view = "com/moakiee/thunderbolt/api/crafting/batch/BatchJobView";
        data.add(new IntegrationSelection.Candidate("thunderbolt", "native-batch", Set.of("1.21.1-neoforge"),
                false, Set.of("ThunderboltCpuMixin", "ThunderboltJobAccessor", "ThunderboltOutputMixin"),
                List.of(method(view, "craftingId", "()Ljava/util/UUID;"),
                        method(view, "insertWaitingFor", "(Lappeng/api/stacks/AEKey;J)V"),
                        method("com/moakiee/thunderbolt/core/crafting/batch/ParallelBatchCpuHelper",
                                "registerPatternOutputs", "(L" + view + ";Lappeng/api/crafting/IPatternDetails;JZ)V"))));
        CANDIDATES = List.copyOf(data);
    }

    private CoreIntegrationCatalog() { }

    public static boolean hasReviewedNeoEcoBinding(String version) {
        return version != null && Set.of("20.5.9", "20.5.10", "20.5.11", "20.5.12", "20.5.13").contains(version);
    }

    /** Required optional injections are selected only when their exact execution and save ABI exists. */
    static IntegrationSelection.Candidate guardExecutionAbi(IntegrationSelection.Candidate candidate) {
        var extra = new ArrayList<IntegrationContract.Member>(candidate.contract());
        if (candidate.dependency().equals("advanced_ae")) {
            var owner = "net/pedroksl/advanced_ae/common/logic/AdvCraftingCPULogic";
            extra.add(new IntegrationContract.Member(owner, "field:cpu",
                    Pattern.quote("Lnet/pedroksl/advanced_ae/common/cluster/AdvCraftingCPU;")));
            extra.add(new IntegrationContract.Member(owner, "field:usedOps", Pattern.quote("[I")));
            extra.add(method(owner, "executeCrafting", "(ILappeng/me/service/CraftingService;"
                    + "Lappeng/api/networking/energy/IEnergyService;Lnet/minecraft/world/level/Level;)I"));
            extra.add(method(owner, "insert", "(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J"));
            extra.add(method(owner, "finishJob", "(Z)V"));
            extra.add(method(owner, "trySubmitJob", "(Lappeng/api/networking/IGrid;"
                    + "Lappeng/api/networking/crafting/ICraftingPlan;Lappeng/api/networking/security/IActionSource;"
                    + "Lappeng/api/networking/crafting/ICraftingRequester;)"
                    + "Lappeng/api/networking/crafting/ICraftingSubmitResult;"));
            extra.add(method(owner, "tickCraftingLogic", "(Lappeng/api/networking/energy/IEnergyService;"
                    + "Lappeng/me/service/CraftingService;)V"));
            var descriptor = switch (candidate.variant()) {
                case "advanced-cpu-1201" -> "(Lnet/minecraft/nbt/CompoundTag;)V";
                case "advanced-cpu-1211" -> "(Lnet/minecraft/nbt/CompoundTag;"
                        + "Lnet/minecraft/core/HolderLookup$Provider;)V";
                case "advanced-cpu-26" -> null;
                default -> throw new IllegalArgumentException("unknown AdvancedAE Core contract");
            };
            if (descriptor != null) {
                extra.add(method(owner, "readFromNBT", descriptor));
                extra.add(method(owner, "writeToNBT", descriptor));
            } else {
                extra.add(method(owner, "readFromNBT", "(Lnet/minecraft/world/level/storage/ValueInput;)V"));
                extra.add(method(owner, "writeToNBT", "(Lnet/minecraft/world/level/storage/ValueOutput;)V"));
            }
        } else if (candidate.dependency().equals("neoecoae") && !candidate.mixins().contains("NeoEcoGridMixin")) {
            var logic = "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPULogic";
            var cpu = "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPU";
            extra.add(new IntegrationContract.Member(logic, "field:cpu", Pattern.quote("L" + cpu + ";")));
            extra.add(method(cpu, "getGrid", "()Lappeng/api/networking/IGrid;"));
        } else if (candidate.dependency().equals("ae2lt")) {
            var owner = "com/moakiee/ae2lt/crafting/timewheel/Ae2LtTimeWheelCraftingCpuLogic";
            var job = "L" + owner + "$TimeWheelJob;";
            extra.add(new IntegrationContract.Member(owner, "field:pendingJobTag",
                    Pattern.quote("Lnet/minecraft/nbt/CompoundTag;")));
            extra.add(method(owner, "insertWaitingFor", "(" + job + "Lappeng/api/stacks/AEKey;J)V"));
            extra.add(method(owner, "extractWaitingFor", "(" + job + "Lappeng/api/stacks/AEKey;J)J"));
            extra.add(method(owner, "finishJob", "(Z)V"));
            extra.add(method(owner, "trySubmitJob", "(Lappeng/api/networking/IGrid;"
                    + "Lappeng/api/networking/crafting/ICraftingPlan;Lappeng/api/networking/security/IActionSource;"
                    + "Lappeng/api/networking/crafting/ICraftingRequester;)"
                    + "Lappeng/api/networking/crafting/ICraftingSubmitResult;"));
            var tags = "(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V";
            extra.add(method(owner, "readFromNBT", tags));
            extra.add(method(owner, "writeToNBT", tags));
            extra.add(method(owner, "restoreJobFromNBT", "(Lnet/minecraft/nbt/CompoundTag;"
                    + "Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"));
            extra.add(method(owner, "tickCraftingLogic", "(Lappeng/api/networking/energy/IEnergyService;"
                    + "Lappeng/me/service/CraftingService;IJLcom/moakiee/thunderbolt/core/crafting/batch/"
                    + "TickProviderDispatchSchedule;)L" + owner + "$TickUsage;"));
        }
        return new IntegrationSelection.Candidate(candidate.dependency(), candidate.variant(), candidate.targets(),
                candidate.clientOnly(), candidate.mixins(), extra);
    }

    private static IntegrationContract.Member method(String owner, String name, String descriptor) {
        return new IntegrationContract.Member(owner, "method:" + name, Pattern.quote(descriptor));
    }
}
