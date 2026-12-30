package com.ctux.ae2craftingtime.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ctux.ae2craftingtime.core.AelisPlanTtc;
import com.ctux.ae2craftingtime.core.PresentationHooks;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class PresentationHookBoundaryTest {
    @Test
    void aelis124RequiresTheSharedMaterialTooltipAndAllItsHooks() {
        var screen = new ClassNode();
        var draw = add(screen, "drawFG", "()V");
        for (int i = 0; i < 4; i++) call(draw, "ae2craftingtime$drawTtc");
        call(add(screen, "drawBG", "()V"), "ae2craftingtime$summaryHeight");
        var render = add(screen, "render", "()V");
        call(render, "ae2craftingtime$tooltipMouse");
        call(render, "hoveredMaterialRow");
        call(render, "m_280666_");
        var forgeTooltip = render.instructions.getLast();
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "ae2craftingtime$ttcTooltip");
        assertTrue(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "renderComponentTooltip");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        render.instructions.remove(forgeTooltip);
        assertTrue(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "ae2craftingtime$ttcTooltip");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
    }

    @Test
    void aelis121RequiresBothTooltipSitesAndAllFourReturns() {
        var screen = new ClassNode();
        var draw = add(screen, "drawFG", "()V");
        for (int i = 0; i < 4; i++) call(draw, "ae2craftingtime$drawTtc");
        call(add(screen, "drawBG", "()V"), "ae2craftingtime$summaryHeight");
        var render = add(screen, "render", "()V");
        call(render, "ae2craftingtime$tooltipMouse");
        call(render, "ae2craftingtime$ttcTooltip");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "ae2craftingtime$ttcTooltip");
        assertTrue(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "ae2craftingtime$ttcTooltip");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
    }

    @Test
    void aelisRequiresTheScreenTooltipAndBothLayoutChanges() {
        var screen = new ClassNode();
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        var draw = add(screen, "drawFG", "()V");
        for (int i = 0; i < 3; i++) call(draw, "ae2craftingtime$drawTtc");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(add(screen, "drawBG", "()V"), "ae2craftingtime$summaryHeight");
        var render = add(screen, "m_88315_", "()V");
        call(render, "ae2craftingtime$tooltipMouse");
        for (int i = 0; i < 3; i++) call(render, "ae2craftingtime$ttcTooltip");
        assertTrue(IntegrationMixinPlugin.aelisScreenReady(screen));
        call(render, "ae2craftingtime$ttcTooltip");
        assertFalse(IntegrationMixinPlugin.aelisScreenReady(screen));
        var layout = new ClassNode();
        assertFalse(IntegrationMixinPlugin.aelisLayoutReady(layout));
        call(add(layout, "fit", "()V"), "ae2craftingtime$panelCap");
        assertFalse(IntegrationMixinPlugin.aelisLayoutReady(layout));
        call(add(layout, "columns", "()V"), "ae2craftingtime$columnEnd");
        assertTrue(IntegrationMixinPlugin.aelisLayoutReady(layout));
        var plugin = new IntegrationMixinPlugin();
        try {
            plugin.postApply("layout", layout, "test.AelisPlanLayoutMixin", null);
            plugin.postApply("screen", screen, "test.AelisPlanScreenMixin", null);
            assertFalse(AelisPlanTtc.ready());
            render.instructions.remove(render.instructions.getLast());
            plugin.postApply("screen", screen, "test.AelisPlanScreenMixin", null);
            assertTrue(AelisPlanTtc.ready());
            plugin.postApply("layout", new ClassNode(), "test.AelisPlanLayoutMixin", null);
            assertFalse(AelisPlanTtc.ready());
        } finally {
            AelisPlanTtc.layoutReady(false);
            AelisPlanTtc.screenReady(false);
        }
    }
    @Test
    void rendererNeedsEveryTransformedCallSiteInBothAdapters() {
        for (boolean newest : new boolean[] {false, true}) {
            var node = renderer(newest);
            assertTrue(IntegrationMixinPlugin.tableReady(node));
            for (var method : node.methods) {
                for (var instruction : method.instructions.toArray()) {
                    var call = (MethodInsnNode) instruction;
                    var original = call.name;
                    call.name = "unrelated";
                    assertFalse(IntegrationMixinPlugin.tableReady(node), original);
                    call.name = original;
                    var duplicate = call.clone(null);
                    method.instructions.add(duplicate);
                    assertFalse(IntegrationMixinPlugin.tableReady(node), original);
                    method.instructions.remove(duplicate);
                }
            }
            method(node, "getScrollableRows").desc = "(J)I";
            assertFalse(IntegrationMixinPlugin.tableReady(node));
        }
        assertFalse(IntegrationMixinPlugin.tableReady(new ClassNode()));
    }

    @Test
    void screenAndCpuRequireTheirOwnMatchingCalls() {
        var screen = new ClassNode();
        var input = add(screen, "ae2craftingtime$clickedTableIndex", "(DD)I");
        call(input, "of");
        assertFalse(IntegrationMixinPlugin.inputReady(screen));
        call(input, "entryAt");
        assertFalse(IntegrationMixinPlugin.inputReady(screen));
        call(add(screen, "ae2craftingtime$clickedEntry", "()V"), "ae2craftingtime$clickedTableIndex");
        assertFalse(IntegrationMixinPlugin.inputReady(screen));
        call(add(screen, "ae2craftingtime$handleClickedStats", "()V"), "ae2craftingtime$clickedEntry");
        assertTrue(IntegrationMixinPlugin.inputReady(screen));
        assertFalse(IntegrationMixinPlugin.inputReady(new ClassNode()));

        var cpu = new ClassNode();
        call(add(cpu, "drawBackgroundLayer", "()V"), "ae2craftingtime$drawTtc");
        assertFalse(IntegrationMixinPlugin.cpuReady(cpu));
        call(add(cpu, "getTooltip", "(II)Lappeng/client/gui/Tooltip;"), "ae2craftingtime$fullTtcTooltip");
        assertTrue(IntegrationMixinPlugin.cpuReady(cpu));
        assertFalse(IntegrationMixinPlugin.cpuReady(new ClassNode()));
        var plugin = new IntegrationMixinPlugin();
        var empty = new ClassNode();
        try {
            plugin.postApply("plan", screen, "test.CraftConfirmScreenMixin", null);
            plugin.postApply("status", empty, "test.CraftingCPUScreenMixin", null);
            plugin.postApply("table", renderer(false), "test.AbstractTableRendererMixin", null);
            assertTrue(PresentationHooks.table(false));
            assertFalse(PresentationHooks.table(true));
            plugin.postApply("status", screen, "test.CraftingCPUScreenMixin", null);
            assertTrue(PresentationHooks.table(true));
            plugin.postApply("card", cpu, "test.CPUSelectionListMixin", null);
            plugin.postApply("table", empty, "test.AbstractTableRendererMixin", null);
            assertFalse(PresentationHooks.table(true));
            assertFalse(PresentationHooks.table(false));
            assertTrue(PresentationHooks.cpu());
            plugin.postApply("card", empty, "test.CPUSelectionListMixin", null);
            assertFalse(PresentationHooks.cpu());
        } finally {
            PresentationHooks.tableRenderer(false);
            PresentationHooks.statusInput(false);
            PresentationHooks.planInput(false);
            PresentationHooks.cpuCard(false);
        }
    }

    @Test void cpuOrderingRequiresOriginalCallSitesAndEagerHooks() {
        var node = new ClassNode();
        var init = add(node, "<init>", "()V");
        var update = add(node, "updateBeforeRender", "()V");
        var draw = add(node, "drawBackgroundLayer", "()V");
        var hit = add(node, "hitTestCpu", "()V");
        var tooltip = add(node, "getTooltip", "()V");
        var mouse = add(node, "onMouseUp", "()V");
        var cpus = "appeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuList";
        var scroll = "appeng/client/gui/widgets/Scrollbar";
        var list = "appeng/client/gui/widgets/CPUSelectionList";
        var cpuEntry = "(Lappeng/client/Point;)Lappeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuListEntry;";
        assertFalse(IntegrationMixinPlugin.cpuOrderTargetReady(node));
        call(update, cpus, "cpus", "()Ljava/util/List;");
        for (int i = 0; i < 3; i++) call(draw, cpus, "cpus", "()Ljava/util/List;");
        for (int i = 0; i < 2; i++) call(hit, cpus, "cpus", "()Ljava/util/List;");
        for (int i = 0; i < 2; i++) call(draw, scroll, "getCurrentScroll", "()I");
        call(hit, scroll, "getCurrentScroll", "()I");
        call(draw, "java/util/List", "subList", "(II)Ljava/util/List;");
        call(tooltip, list, "hitTestCpu", cpuEntry);
        call(mouse, list, "hitTestCpu", cpuEntry);
        assertTrue(IntegrationMixinPlugin.cpuOrderTargetReady(node));
        for (var method : node.methods) {
            for (var instruction : method.instructions.toArray()) {
                var replacement = new org.objectweb.asm.tree.InsnNode(Opcodes.NOP);
                method.instructions.set(instruction, replacement);
                assertFalse(IntegrationMixinPlugin.cpuOrderTargetReady(node), method.name);
                method.instructions.set(replacement, instruction);
            }
        }
        var mouseHit = (MethodInsnNode) mouse.instructions.getFirst();
        mouseHit.desc = "()V";
        assertFalse(IntegrationMixinPlugin.cpuOrderTargetReady(node));
        mouseHit.desc = cpuEntry;
        call(init, "ae2craftingtime$open");
        for (var name : new String[] {"prepareDisplay", "refresh"})
            call(update, "ae2craftingtime$" + name);
        for (var name : new String[] {"beginDraw", "sliceTtcFrame"}) call(draw, "ae2craftingtime$" + name);
        assertTrue(IntegrationMixinPlugin.cpuOrderReady(node));
        for (var method : new MethodNode[] {init, update, draw}) {
            for (var instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode call) ||
                        !call.name.startsWith("ae2craftingtime$")) continue;
                var replacement = new org.objectweb.asm.tree.InsnNode(Opcodes.NOP);
                method.instructions.set(instruction, replacement);
                assertFalse(IntegrationMixinPlugin.cpuOrderReady(node), method.name);
                method.instructions.set(replacement, instruction);
            }
        }
        assertTrue(IntegrationMixinPlugin.cpuOrderReady(node));
        var plugin = new IntegrationMixinPlugin();
        var mixin = "test.CPUSelectionListOrderMixin";
        try {
            plugin.preApply("list", node, mixin, null);
            plugin.postApply("list", node, mixin, null);
            plugin.preApply("other", new ClassNode(), "test.OtherMixin", null);
            plugin.postApply("other", new ClassNode(), "test.OtherMixin", null);
            assertTrue(PresentationHooks.cpuOrder());
            plugin.preApply("list", new ClassNode(), mixin, null);
            plugin.postApply("list", node, mixin, null);
            assertFalse(PresentationHooks.cpuOrder());
            plugin.preApply("list", node, mixin, null);
            plugin.postApply("list", new ClassNode(), mixin, null);
            assertFalse(PresentationHooks.cpuOrder());
        } finally {
            PresentationHooks.cpuOrder(false);
        }
    }

    private static ClassNode renderer(boolean newest) {
        var node = new ClassNode();
        var render = add(node, "render", newest ? "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
                : "(Lnet/minecraft/client/gui/GuiGraphics;)V");
        for (int i = 0; i < 5; i++) {
            call(render, "ae2craftingtime$cellWidth");
            if (i < 4) call(render, "ae2craftingtime$cellHeight");
        }
        for (int i = 0; i < (newest ? 2 : 3); i++) call(render, "ae2craftingtime$textScale");
        for (int i = 0; i < 2; i++) call(render, "ae2craftingtime$lineHeight");
        call(render, "ae2craftingtime$beginTtcColors");
        for (var name : new String[] {"columnPitch", "rowPitch", "columnCount", "indexColumns",
                "inverseX", "inverseY", "visibleRows", "centeringHeight", "fullRowTooltip", "drawTextWithShadow"}) {
            call(render, "ae2craftingtime$" + name);
        }
        call(add(node, "getScrollableRows", "(I)I"), "ae2craftingtime$scrollRows");
        return node;
    }

    private static MethodNode add(ClassNode node, String name, String descriptor) {
        var method = new MethodNode(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
        node.methods.add(method);
        return method;
    }

    private static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    private static void call(MethodNode method, String name) {
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "example/Target", name, "()V", false));
    }

    private static void call(MethodNode method, String owner, String name, String descriptor) {
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, descriptor, false));
    }
}
