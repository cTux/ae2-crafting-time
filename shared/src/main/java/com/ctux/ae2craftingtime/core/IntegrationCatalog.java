package com.ctux.ae2craftingtime.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Explicit API order, never dependency-version string order. */
public final class IntegrationCatalog {
    private IntegrationCatalog() {}

    private static final Set<String> PRE_26 = Set.of("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge");
    private static final String ECO = "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPULogic";
    private static final String BATCH = "(Lcn/dancingsnow/neoecoae/api/me/ExecutingCraftingJob;"
            + "Lcn/dancingsnow/neoecoae/impl/crafting/fastpath/ECOExtractedPatternExecution;";

    public static final List<IntegrationSelection.Candidate> CANDIDATES = List.of(
            new IntegrationSelection.Candidate("appliedenhancements", "aelis-plan-114", Set.of("1.20.1-forge"), true,
                    Set.of("AelisPlanScreenMixin", "AelisPlanLayoutMixin"), aelis("m_88315_")),
            new IntegrationSelection.Candidate("appliedenhancements", "aelis-plan-121", Set.of("1.21.1-neoforge"), true,
                    Set.of("AelisPlanScreenMixin", "AelisPlanLayoutMixin"), aelis("render")),
            new IntegrationSelection.Candidate("ae2ct", "tree-layout", PRE_26, true,
                    Set.of("CraftingTreeNewWidgetMixin"), treeLayout()),
            new IntegrationSelection.Candidate("ae2ct", "tree-helper", PRE_26, true,
                    Set.of("CraftingTreeWidgetMixin"), treeHelper()),
            new IntegrationSelection.Candidate("neoecoae", "external-cpu", Set.of("1.20.1-forge"), false,
                    Set.of("NeoEcoStatusCpuMixin", "NeoEcoStatusEntryMixin", "NeoEcoStatusPageMixin",
                            "NeoEcoStatusGridMixin", "NeoEcoStatusCardMixin"),
                    List.of(new IntegrationContract.Member(
                            "cn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat",
                            "method:remainingMillis", "\\(Lcn/dancingsnow/neoecoae/"
                                    + "(?:crafting/execution|grid/crafting/execution/cpu)/ECOCraftingCPU;\\)"
                                    + "Ljava/util/OptionalDouble;"))),
            eco("batched-long", "1.20.1-forge", "NeoEcoLongBatchDispatchMixin", BATCH + "JZ)V"),
            eco("pending-accounting", "1.20.1-forge", "NeoEcoPendingDispatchMixin",
                    "(L" + ECO + "$PendingPatternAccounting;)V"),
            new IntegrationSelection.Candidate("neoecoae", "grid-lifecycle", Set.of("1.21.1-neoforge"), false,
                    Set.of("NeoEcoGridMixin", "NeoEcoLifecycleMixin", "NeoEcoDeliveryMixin"), ecoGrid()),
            eco("batched-int", "1.21.1-neoforge", "NeoEcoIntBatchDispatchMixin", BATCH + "I)V"),
            advanced("advanced-cpu-1201", "1.20.1-forge", "AdvancedCpuEstimate1201Mixin"),
            advanced("advanced-cpu-1211", "1.21.1-neoforge", "AdvancedCpuEstimate1211Mixin"),
            advanced("advanced-cpu-26", "26.1.2-neoforge", "AdvancedCpuEstimate26Mixin"),
            new IntegrationSelection.Candidate("ae2lt", "time-wheel", Set.of("1.20.1-forge", "1.21.1-neoforge"),
                    false, Set.of("Ae2LtTimeWheelCraftingCpuLogicMixin", "Ae2LtEstimateMixin",
                            "LightningPlanScreenMixin", "LightningPlanTableMixin"),
                    List.of(new IntegrationContract.Member("com/moakiee/ae2lt/crafting/timewheel/"
                            + "Ae2LtTimeWheelCraftingCpuLogic", "", ""))),
            singleton("merequester", "requester-screen", PRE_26, true, "MERequesterScreenMixin",
                    "com/almostreliable/merequester/client/abstraction/AbstractRequesterScreen"));

    private static IntegrationSelection.Candidate singleton(String dependency, String variant, Set<String> targets,
            boolean client, String mixin, String owner) {
        return new IntegrationSelection.Candidate(dependency, variant, targets, client, Set.of(mixin),
                List.of(new IntegrationContract.Member(owner, "", "")));
    }

    private static List<IntegrationContract.Member> aelis(String render) {
        var screen = "com/appliedenhancements/client/plan/AelisCraftConfirmScreen";
        var layout = "com/appliedenhancements/client/plan/AelisPlanLayout";
        var row = "com/appliedenhancements/client/plan/AelisPlanRows$Row";
        var members = new ArrayList<IntegrationContract.Member>();
        members.add(method(screen, "drawFG", "(Lnet/minecraft/client/gui/GuiGraphics;IIII)V"));
        members.add(method(screen, "drawBG", "(Lnet/minecraft/client/gui/GuiGraphics;IIIIF)V"));
        members.add(method(screen, render, "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"));
        members.add(method(screen, "rowUnderMouse", "(DD)L" + row + ";"));
        for (var name : List.of("rows", "visible"))
            members.add(new IntegrationContract.Member(screen, "field:" + name, "Ljava/util/List;"));
        members.add(new IntegrationContract.Member(screen, "field:scroll", "I"));
        members.add(new IntegrationContract.Member(screen, "field:view", "L" + screen + "\\$View;"));
        members.add(new IntegrationContract.Member(screen, "field:layout", "L" + layout + ";"));
        members.add(method(layout, "fit", "(II)L" + layout + ";"));
        members.add(method(layout, "width", "()I"));
        members.add(method(layout, "visibleRows", "()I"));
        members.add(method(layout, "columns", "(Z)L" + layout + "$Columns;"));
        members.add(method(layout + "$Columns", "<init>", "(IZ)V"));
        members.add(method(row, "key", "()Ljava/lang/Object;"));
        for (var name : List.of("craft", "missing", "cyclic"))
            members.add(method(row, name, "()Ljava/math/BigInteger;"));
        return members;
    }

    private static IntegrationSelection.Candidate advanced(String variant, String target, String estimateMixin) {
        return new IntegrationSelection.Candidate("advanced_ae", variant, Set.of(target), false,
                Set.of("AdvancedCraftingCpuLogicMixin", estimateMixin),
                List.of(new IntegrationContract.Member("net/pedroksl/advanced_ae/common/logic/AdvCraftingCPULogic",
                        "", "")));
    }

    private static List<IntegrationContract.Member> ecoGrid() {
        var logic = "cn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPULogic";
        var cpu = "cn/dancingsnow/neoecoae/grid/crafting/execution/cpu/ECOCraftingCPU";
        var delivery = "cn/dancingsnow/neoecoae/grid/crafting/execution/output/ECOCraftingOutputDelivery";
        var claim = "cn/dancingsnow/neoecoae/api/me/output/ECOCraftingOutputClaimRequest";
        var events = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingLifecycle";
        var dispatch = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingDispatchEvent";
        var context = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingJobContext";
        var result = "cn/dancingsnow/neoecoae/api/me/lifecycle/ECOCraftingJobResult";
        return List.of(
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
                method(logic, "getProcessingJobId", "()Ljava/util/UUID;"),
                method(logic, "hasJob", "()Z"),
                method(logic, "getFinalJobOutput", "()Lappeng/api/stacks/GenericStack;"),
                method(logic, "recordCompletedCraftingWork", "(JLappeng/api/stacks/AEKeyType;)V"),
                method(cpu, "getLogic", "()L" + logic + ";"),
                method(cpu, "getGrid", "()Lappeng/api/networking/IGrid;"),
                new IntegrationContract.Member(delivery, "field:host", "L" + logic + ";"),
                method(delivery, "insert",
                        "(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Ljava/lang/Long;"
                        + "Ljava/lang/Boolean;)J"),
                method(delivery, "insertExactForJob",
                        "(Ljava/util/UUID;Lappeng/api/stacks/AEKey;Ljava/math/BigInteger;"
                        + "Lappeng/api/config/Actionable;)Ljava/math/BigInteger;"),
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
                method(result, "successful", "()Z"));
    }

    private static IntegrationSelection.Candidate eco(String variant, String target, String mixin, String descriptor) {
        return new IntegrationSelection.Candidate("neoecoae", variant, Set.of(target), false,
                Set.of("ECOCraftingCpuLogicMixin", "NeoEcoEstimateMixin", mixin),
                List.of(method(ECO, "recordPushedPattern", descriptor),
                        method(ECO, "getCraftingJobId", "()Ljava/util/UUID;")));
    }

    private static List<IntegrationContract.Member> widget(String owner, String node, String clickReturn) {
        var members = new ArrayList<IntegrationContract.Member>();
        for (var field : List.of("outputX", "outputY", "spacingX", "spacingY")) {
            members.add(new IntegrationContract.Member(owner, "field:" + field, "I"));
        }
        // Minecraft GUI names differ between production mappings; addon-owned types do not.
        members.add(new IntegrationContract.Member(owner, "method:draw", "\\(L[^;]+;IIII\\)V"));
        members.add(new IntegrationContract.Member(owner, "method:drawNode",
                "\\(L[^;]+;" + Pattern.quote("L" + node + ";)V")));
        members.add(method(owner, "mouseClicked", "(DDI)" + clickReturn));
        return members;
    }

    private static List<IntegrationContract.Member> treeHelper() {
        var owner = "com/neuvillette/ae2ct/gui/CraftingTreeWidget";
        var node = "com/neuvillette/ae2ct/api/CraftingTreeHelper$Node";
        var members = widget(owner, node, "Z");
        members.add(method(owner, "getMousePoint", "(DD)Ljava/awt/Point;"));
        members.add(new IntegrationContract.Member(node, "", ""));
        return members;
    }

    private static List<IntegrationContract.Member> treeLayout() {
        var owner = "com/vcwdfca/ae2ct/gui/CraftingTreeWidget";
        var entry = "com/vcwdfca/ae2ct/tree/LegacyTreeLayout$Entry";
        var members = widget(owner, entry, "V");
        members.add(new IntegrationContract.Member(owner, "method:updateTooltip", "\\(L[^;]+;II\\)V"));
        members.add(method(owner, "getMouseEntry", "(DD)L" + entry + ";"));
        members.add(method(entry, "node", "()Lcom/vcwdfca/ae2ct/tree/LegacyTreeNode;"));
        members.add(method(entry, "point", "()Ljava/awt/Point;"));
        return members;
    }

    private static IntegrationContract.Member method(String owner, String name, String descriptor) {
        return new IntegrationContract.Member(owner, "method:" + name, Pattern.quote(descriptor));
    }
}
