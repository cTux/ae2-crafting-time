package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.client.Point;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.CPUSelectionList;
import appeng.client.gui.widgets.Scrollbar;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.ctux.ae2craftingtime.core.CpuTtcCache;
import com.ctux.ae2craftingtime.core.CpuTtcDisplayOrder;
import com.ctux.ae2craftingtime.mc1201.CpuTtcClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CPUSelectionList.class)
public abstract class CPUSelectionListOrderMixin {
    @Unique
    private static final String AE2CRAFTINGTIME_CPUS =
            "Lappeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuList;cpus()Ljava/util/List;";

    @Shadow(remap = false)
    @Final
    private CraftingStatusMenu menu;

    @Shadow(remap = false)
    @Final
    private Scrollbar scrollbar;

    @Shadow(remap = false)
    @Final
    private Blitter buttonBg;

    @Shadow(remap = false)
    private Rect2i bounds;

    @Unique
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$displayed = List.of();

    @Unique
    private Map<Integer, CpuTtcCache.CpuView> ae2craftingtime$drawn = Map.of();

    @Unique
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$drawnList = List.of();

    @Unique
    private boolean ae2craftingtime$paged;

    @Unique
    private int ae2craftingtime$drawnScroll = -1;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 0)
    private void ae2craftingtime$open(CallbackInfo ci) {
        CpuTtcClient.open(menu);
        // NeoEco supplies only the acknowledged page and cancels AE2's normal list update.
        // Detect the interface actually applied to this menu without linking the optional API.
        for (var type : CraftingStatusMenu.class.getInterfaces()) {
            if (type.getName().equals("cn.dancingsnow.neoecoae.api.me.menu.ECOCpuListPageHost")) {
                ae2craftingtime$paged = true;
                break;
            }
        }
    }

    @Inject(method = "updateBeforeRender", at = @At("HEAD"), remap = false, require = 0)
    private void ae2craftingtime$prepareDisplay(CallbackInfo ci) {
        if (!ae2craftingtime$paged) ae2craftingtime$displayed = CpuTtcClient.displayList(menu);
    }

    @Inject(method = "updateBeforeRender", at = @At("RETURN"), remap = false, require = 0)
    private void ae2craftingtime$refresh(CallbackInfo ci) {
        if (!ae2craftingtime$paged)
            CpuTtcClient.refresh(menu, ae2craftingtime$displayed, scrollbar.getCurrentScroll());
    }

    @Inject(method = "drawBackgroundLayer", at = @At("HEAD"), remap = false, require = 0)
    private void ae2craftingtime$beginDraw(CallbackInfo ci) {
        if (ae2craftingtime$paged) {
            // The scroll offset is global, but index zero is already the first visible CPU.
            CpuTtcClient.refresh(menu, menu.cpuList.cpus(), 0);
            return;
        }
        ae2craftingtime$drawnList = List.copyOf(ae2craftingtime$displayed);
        var drawn = new LinkedHashMap<Integer, CpuTtcCache.CpuView>();
        ae2craftingtime$drawnList.forEach(cpu -> drawn.put(cpu.serial(), CpuTtcClient.view(cpu)));
        ae2craftingtime$drawn = Map.copyOf(drawn);
    }

    @WrapOperation(method = "drawBackgroundLayer", at = @At(value = "INVOKE", target = AE2CRAFTINGTIME_CPUS,
            remap = false), remap = false, require = 0)
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$drawList(
            CraftingStatusMenu.CraftingCpuList instance,
            Operation<List<CraftingStatusMenu.CraftingCpuListEntry>> original) {
        return !ae2craftingtime$paged && com.ctux.ae2craftingtime.core.PresentationHooks.cpuOrder()
                ? ae2craftingtime$displayed : original.call(instance);
    }

    @WrapOperation(method = "hitTestCpu", at = @At(value = "INVOKE", target = AE2CRAFTINGTIME_CPUS,
            remap = false), remap = false, require = 0)
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$hitList(
            CraftingStatusMenu.CraftingCpuList instance,
            Operation<List<CraftingStatusMenu.CraftingCpuListEntry>> original) {
        if (ae2craftingtime$paged || !com.ctux.ae2craftingtime.core.PresentationHooks.cpuOrder()) return original.call(instance);
        return ae2craftingtime$drawnScroll < 0 ? List.of() : ae2craftingtime$drawnList;
    }

    @WrapOperation(method = "updateBeforeRender", at = @At(value = "INVOKE", target = AE2CRAFTINGTIME_CPUS,
            remap = false), remap = false, require = 0)
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$rangeList(
            CraftingStatusMenu.CraftingCpuList instance,
            Operation<List<CraftingStatusMenu.CraftingCpuListEntry>> original) {
        return !ae2craftingtime$paged && com.ctux.ae2craftingtime.core.PresentationHooks.cpuOrder()
                ? ae2craftingtime$displayed : original.call(instance);
    }

    @WrapOperation(method = "drawBackgroundLayer", at = @At(value = "INVOKE",
            target = "Lappeng/client/gui/widgets/Scrollbar;getCurrentScroll()I", remap = false),
            remap = false, require = 0)
    private int ae2craftingtime$captureScroll(Scrollbar instance, Operation<Integer> original) {
        ae2craftingtime$drawnScroll = original.call(instance);
        return ae2craftingtime$drawnScroll;
    }

    @ModifyVariable(method = "drawBackgroundLayer", at = @At("STORE"), ordinal = 0, require = 0, remap = false)
    private List<CraftingStatusMenu.CraftingCpuListEntry> ae2craftingtime$sliceTtcFrame(
            List<CraftingStatusMenu.CraftingCpuListEntry> original) {
        if (ae2craftingtime$paged || !CpuTtcClient.ttcOrderActive(menu)) return original;
        return CpuTtcDisplayOrder.visibleSlice(ae2craftingtime$drawnList, ae2craftingtime$drawnScroll,
                original.size());
    }

    @WrapOperation(method = "hitTestCpu", at = @At(value = "INVOKE",
            target = "Lappeng/client/gui/widgets/Scrollbar;getCurrentScroll()I", remap = false),
            remap = false, require = 0)
    private int ae2craftingtime$useDrawnScroll(Scrollbar instance, Operation<Integer> original) {
        return !ae2craftingtime$paged && com.ctux.ae2craftingtime.core.PresentationHooks.cpuOrder()
                ? CpuTtcDisplayOrder.inputScroll(ae2craftingtime$drawnScroll) : original.call(instance);
    }

    @WrapOperation(method = { "getTooltip", "onMouseUp" }, at = @At(value = "INVOKE",
            target = "Lappeng/client/gui/widgets/CPUSelectionList;hitTestCpu(Lappeng/client/Point;)"
                    + "Lappeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuListEntry;",
            remap = false), remap = false, require = 0)
    private CraftingStatusMenu.CraftingCpuListEntry ae2craftingtime$hitTtcFrame(
            CPUSelectionList instance, Point mousePos,
            Operation<CraftingStatusMenu.CraftingCpuListEntry> original) {
        if (ae2craftingtime$paged || !CpuTtcClient.ttcOrderActive(menu)) return original.call(instance, mousePos);
        var index = CpuTtcDisplayOrder.hitIndex(mousePos.getX(), mousePos.getY(), bounds.getX(), bounds.getY(),
                buttonBg.getSrcWidth(), buttonBg.getSrcHeight(), ae2craftingtime$drawnScroll,
                ae2craftingtime$drawnList.size());
        if (index < 0) return null;
        var cpu = ae2craftingtime$drawnList.get(index);
        var drawn = ae2craftingtime$drawn.get(cpu.serial());
        return drawn != null && CpuTtcClient.stillCurrent(menu, drawn) ? cpu : null;
    }
}
