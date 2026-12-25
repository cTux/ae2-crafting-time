package com.ctux.ae2craftingtime.core;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Server-side execution adapters shared by Core and the legacy Time selector. */
public final class IntegrationDataCatalog {
    private static final String ECO = "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPULogic";
    private static final String BATCH = "(Lcn/dancingsnow/neoecoae/api/me/ExecutingCraftingJob;"
            + "Lcn/dancingsnow/neoecoae/impl/crafting/fastpath/ECOExtractedPatternExecution;";

    public static final List<IntegrationSelection.Candidate> CANDIDATES = List.of(
            eco("batched-long", "1.20.1-forge", "NeoEcoLongBatchDispatchMixin", BATCH + "JZ)V"),
            eco("pending-accounting", "1.20.1-forge", "NeoEcoPendingDispatchMixin",
                    "(L" + ECO + "$PendingPatternAccounting;)V"),
            new IntegrationSelection.Candidate("neoecoae", "grid-long", Set.of("1.21.1-neoforge"), false,
                    Set.of("NeoEcoGridMixin", "NeoEcoGridAccessMixin", "NeoEcoLifecycleMixin", "NeoEcoDeliveryMixin"), ecoGrid(false, false)),
            new IntegrationSelection.Candidate("neoecoae", "grid-lifecycle", Set.of("1.21.1-neoforge"), false,
                    Set.of("NeoEcoGridMixin", "NeoEcoGridAccessMixin", "NeoEcoLifecycleMixin", "NeoEcoDeliveryMixin",
                            "NeoEcoExactDeliveryMixin"), ecoGrid(true, false)),
            new IntegrationSelection.Candidate("neoecoae", "execution-lifecycle", Set.of("1.21.1-neoforge"), false,
                    Set.of("NeoEcoGridMixin", "NeoEcoExecutionAccessMixin", "NeoEcoExecutionLifecycleMixin",
                            "NeoEcoExecutionDeliveryMixin"), ecoGrid(false, true)),
            new IntegrationSelection.Candidate("neoecoae", "batched-int", Set.of("1.21.1-neoforge"), false,
                    Set.of("NeoEcoGridMixin", "NeoEcoLegacyAccessMixin", "NeoEcoIntBatchDispatchMixin"), ecoLegacy()),
            advanced("advanced-cpu-1201", "1.20.1-forge", "AdvancedCpuEstimate1201Mixin"),
            advanced("advanced-cpu-1211", "1.21.1-neoforge", "AdvancedCpuEstimate1211Mixin"),
            advanced("advanced-cpu-26", "26.1.2-neoforge", "AdvancedCpuEstimate26Mixin"),
            new IntegrationSelection.Candidate("ae2lt", "time-wheel", Set.of("1.20.1-forge", "1.21.1-neoforge"),
                    false, Set.of("Ae2LtTimeWheelCraftingCpuLogicMixin", "Ae2LtEstimateMixin"),
                    List.of(new IntegrationContract.Member("com/moakiee/ae2lt/crafting/timewheel/"
                            + "Ae2LtTimeWheelCraftingCpuLogic", "", ""))));

    private static IntegrationSelection.Candidate advanced(String variant, String target, String estimateMixin) {
        return new IntegrationSelection.Candidate("advanced_ae", variant, Set.of(target), false,
                Set.of("AdvancedCraftingCpuLogicMixin", estimateMixin),
                List.of(new IntegrationContract.Member("net/pedroksl/advanced_ae/common/logic/AdvCraftingCPULogic",
                        "", "")));
    }

    private static IntegrationSelection.Candidate eco(String variant, String target, String mixin, String descriptor) {
        return new IntegrationSelection.Candidate("neoecoae", variant, Set.of(target), false,
                Set.of("ECOCraftingCpuLogicMixin", "NeoEcoEstimateMixin", mixin),
                List.of(new IntegrationContract.Member(ECO, "method:recordPushedPattern", Pattern.quote(descriptor)),
                        new IntegrationContract.Member(ECO, "method:getCraftingJobId",
                                Pattern.quote("()Ljava/util/UUID;"))));
    }

    private static List<IntegrationContract.Member> ecoLegacy() {
        var members = ecoLogic(ECO, "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPU", true);
        members.add(method(ECO, "recordPushedPattern", BATCH + "I)V"));
        members.add(method(ECO, "finishJob", "(Z)V"));
        members.add(method(ECO, "insert", "(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J"));
        members.add(method("cn/dancingsnow/neoecoae/api/me/ElapsedTimeTracker", "decrementItems",
                "(JLappeng/api/stacks/AEKeyType;)V"));
        return List.copyOf(members);
    }

    private static List<IntegrationContract.Member> ecoLogic(String logic, String cpu, boolean link) {
        return new java.util.ArrayList<>(List.of(
                new IntegrationContract.Member(logic, "field:cpu", "L" + cpu + ";"),
                method(logic, "trySubmitJob",
                        "(Lappeng/api/networking/IGrid;Lappeng/api/networking/crafting/ICraftingPlan;"
                        + "Lappeng/api/networking/security/IActionSource;Lappeng/api/networking/crafting/ICraftingRequester;)"
                        + "Lappeng/api/networking/crafting/ICraftingSubmitResult;"),
                method(logic, "tickCraftingLogic",
                        "(Lappeng/api/networking/energy/IEnergyService;Lappeng/me/service/CraftingService;)V"),
                method(logic, "executeCrafting",
                        "(ILappeng/me/service/CraftingService;Lappeng/api/networking/energy/IEnergyService;"
                        + "Lnet/minecraft/world/level/Level;)I"),
                method(logic, "readFromNBT",
                        "(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"),
                method(logic, "writeToNBT",
                        "(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"),
                link ? method(logic, "getLastLink", "()Lappeng/api/networking/crafting/ICraftingLink;")
                        : method(logic, "getProcessingJobId", "()Ljava/util/UUID;"),
                method(logic, "hasJob", "()Z"),
                method(logic, "getFinalJobOutput", "()Lappeng/api/stacks/GenericStack;"),
                method(cpu, "getGrid", "()Lappeng/api/networking/IGrid;")));
    }

    private static List<IntegrationContract.Member> ecoGrid(boolean exactInsert, boolean execution) {
        var logic = execution ? "cn/dancingsnow/neoecoae/crafting/execution/ECOCraftingCPULogic"
                : "cn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPULogic";
        var cpu = execution ? "cn/dancingsnow/neoecoae/crafting/execution/ECOCraftingCPU"
                : "cn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPU";
        var delivery = execution ? "cn/dancingsnow/neoecoae/crafting/execution/ECOCraftingOutputDelivery"
                : "cn/dancingsnow/neoecoae/grid/crafting/execution/output/ECOCraftingOutputDelivery";
        var claim = "cn/dancingsnow/neoecoae/api/me/output/ECOCraftingOutputClaimRequest";
        var events = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingLifecycle";
        var dispatch = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingDispatchEvent";
        var context = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingJobContext";
        var result = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingJobResult";
        var members = ecoLogic(logic, cpu, execution);
        members.addAll(List.of(
                method(logic, "recordCompletedCraftingWork", "(JLappeng/api/stacks/AEKeyType;)V"),
                method(cpu, "getLogic", "()L" + logic + ";"),
                new IntegrationContract.Member(delivery, "field:host", "L" + logic + ";"),
                method(delivery, "insert",
                        "(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Ljava/lang/Long;"
                        + "Ljava/lang/Boolean;)J"),
                execution ? method(logic, "hasCraftingJob", "(Ljava/util/UUID;)Z")
                        : exactInsert ? method(delivery, "insertExactForJob",
                        "(Ljava/util/UUID;Lappeng/api/stacks/AEKey;Ljava/math/BigInteger;"
                        + "Lappeng/api/config/Actionable;)Ljava/math/BigInteger;")
                        : method("cn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECOCraftingFastPathDispatcher",
                                "tryExactDispatch",
                                "(Lcn/dancingsnow/neoecoae/grid/crafting/execution/dispatch/ECOCraftingDispatchRequest;"
                                + "Lappeng/api/networking/crafting/ICraftingProvider;D"
                                + "Lappeng/api/networking/energy/IEnergyService;Ljava/util/function/Consumer;)J"),
                method(delivery, "claimCraftingOutput",
                        "(L" + claim + ";)Lcn/dancingsnow/neoecoae/api/me/output/ECOCraftingOutputClaimResult;"),
                method(claim, "actualKey", "()Lappeng/api/stacks/AEKey;"),
                method(events, "firePatternDispatched", "(L" + dispatch + ";)V"),
                method(events, "fireJobFinished",
                        "(L" + context + ";L" + result + ";)V"),
                method(dispatch, "job", "()L" + context + ";"),
                method(dispatch, "pattern", "()Lappeng/api/crafting/IPatternDetails;"),
                method(dispatch, "dispatchedCrafts", "()J"),
                method(context, "cpu", "()Lappeng/api/networking/crafting/ICraftingCPU;"),
                method(result, "successful", "()Z")));
        return List.copyOf(members);
    }

    private static IntegrationContract.Member method(String owner, String name, String descriptor) {
        return new IntegrationContract.Member(owner, "method:" + name, Pattern.quote(descriptor));
    }

    private IntegrationDataCatalog() { }
}
