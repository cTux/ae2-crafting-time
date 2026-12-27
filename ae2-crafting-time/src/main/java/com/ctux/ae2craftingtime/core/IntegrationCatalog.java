package com.ctux.ae2craftingtime.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Explicit API order, never dependency-version string order. */
public final class IntegrationCatalog {
    private IntegrationCatalog() {}

    private static final Set<String> PRE_26 = Set.of("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge");
    public static final List<IntegrationSelection.Candidate> CANDIDATES = candidates();

    private static List<IntegrationSelection.Candidate> candidates() {
        var candidates = new ArrayList<IntegrationSelection.Candidate>();
        candidates.addAll(List.of(
            new IntegrationSelection.Candidate("appliedenhancements", "aelis-plan-114", Set.of("1.20.1-forge"), true,
                    Set.of("AelisPlanScreenMixin", "AelisPlanLayoutMixin"), aelis("m_88315_")),
            new IntegrationSelection.Candidate("appliedenhancements", "aelis-plan-121", Set.of("1.21.1-neoforge"), true,
                    Set.of("AelisPlanScreenMixin", "AelisPlanLayoutMixin"), aelis("render")),
            new IntegrationSelection.Candidate("ae2ct", "tree-layout", PRE_26, true,
                    Set.of("CraftingTreeNewWidgetMixin"), treeLayout()),
            new IntegrationSelection.Candidate("ae2ct", "tree-helper", PRE_26, true,
                    Set.of("CraftingTreeWidgetMixin"), treeHelper()),
            new IntegrationSelection.Candidate("data_energistics_trinity_ui", "trinity-material-3-3-5",
                    Set.of("1.21.1-neoforge"), true, Set.of("TrinityMaterialTableMixin"), List.of(method(
                    "com/fish_dan_/data_energistics/client/screen/crafting/confirm/TrinityCraftConfirmMaterialTable",
                    "drawEntry", "(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/Minecraft;"
                            + "Lnet/minecraft/client/gui/Font;Lappeng/menu/me/crafting/CraftingPlanSummaryEntry;II)V"))),
            new IntegrationSelection.Candidate("neoecoae", "external-cpu", Set.of("1.20.1-forge"), false,
                    Set.of("NeoEcoStatusCpuMixin", "NeoEcoStatusEntryMixin", "NeoEcoStatusPageMixin",
                            "NeoEcoStatusGridMixin", "NeoEcoStatusCardMixin"),
                    List.of(new IntegrationContract.Member(
                            "cn/dancingsnow/neoecoae/integration/ae2craftingtime/ECOCraftingTimeCompat",
                            "method:remainingMillis", "\\(Lcn/dancingsnow/neoecoae/"
                                    + "(?:crafting/execution|grid/crafting/execution/cpu)/ECOCraftingCPU;\\)"
                                    + "Ljava/util/OptionalDouble;")))));
        for (var data : IntegrationDataCatalog.CANDIDATES) {
            if (data.dependency().equals("ae2lt")) {
                var hooks = new java.util.HashSet<>(data.mixins());
                hooks.add("LightningPlanScreenMixin");
                hooks.add("LightningPlanTableMixin");
                candidates.add(new IntegrationSelection.Candidate(data.dependency(), data.variant(),
                        data.targets(), data.clientOnly(), Set.copyOf(hooks), data.contract()));
            } else {
                candidates.add(data);
            }
        }
        candidates.add(new IntegrationSelection.Candidate("thunderbolt", "forge-tree-summary", Set.of("1.20.1-forge"), false,
                    Set.of("ThunderboltTreeSummaryMixin"), forgeTreeSummary()));
        candidates.add(singleton("merequester", "requester-screen",
                Set.of("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge"), true, "MERequesterScreenMixin",
                "com/almostreliable/merequester/client/abstraction/AbstractRequesterScreen"));
        return List.copyOf(candidates);
    }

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

    private static List<IntegrationContract.Member> forgeTreeSummary() {
        var api = "com/vcwdfca/ae2ct/api/";
        var helper = "L" + api + "RecipeHelper;";
        return List.of(
                method("com/moakiee/thunderbolt/ae2/crafting/Ae2CraftingTreeSummaryBridge",
                        "attachSupportedIntegration", "(Ljava/lang/Object;Lappeng/api/networking/crafting/ICraftingPlan;"
                                + "Ljava/lang/ClassLoader;)Z"),
                method(api + "ICraftingPlanSummary", "getJob", "()" + helper),
                method(api + "ICraftingPlanSummary", "setJob", "(" + helper + ")V"),
                method(api + "RecipeHelper", "fromCraftingPlan", "(Lappeng/crafting/CraftingPlan;)" + helper));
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
