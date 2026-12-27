package com.ctux.ae2craftingtime.mc1201.mixin;

import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.core.NativeTableLayout;
import com.ctux.ae2craftingtime.core.PresentationHooks;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftConfirmTableRenderer;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.Scrollbar;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ClientConfig;
import com.ctux.ae2craftingtime.core.TtcSort;
import com.ctux.ae2craftingtime.mc1201.AeKeyAmounts;
import com.ctux.ae2craftingtime.mc1201.ClientStats;
import com.ctux.ae2craftingtime.mc1201.ClientStatsRequests;
import com.ctux.ae2craftingtime.mc1201.ClientOptionsRuntime;
import com.ctux.ae2craftingtime.mc1201.PlanPresentation;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.StatsClickHandler;
import com.ctux.ae2craftingtime.mc1201.StatsChatMessages;
import com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog;
import com.ctux.ae2craftingtime.mc1201.TtcBadge;
import com.ctux.ae2craftingtime.mc1201.TtcDetailsClick;
import com.ctux.ae2craftingtime.mc1201.TtcDetailsKeyMapping;
import com.ctux.ae2craftingtime.mc1201.TtcSortButton;
import com.ctux.ae2craftingtime.mc1201.TtcText;
import com.ctux.ae2craftingtime.mc1201.TtcComponents;
import com.ctux.ae2craftingtime.mc1201.RowTextColor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Mixin(CraftConfirmScreen.class)
public abstract class CraftConfirmScreenMixin extends AEBaseScreen<CraftConfirmMenu> implements StatsClickHandler, PlanPresentation {
    @Unique
    private static final int AE2CRAFTINGTIME_TABLE_X = 9;
    @Unique
    private static final int AE2CRAFTINGTIME_TABLE_Y = 19;
    @Unique
    private int ae2craftingtime$ttcSortMode = 2;

    @Shadow(remap = false)
    private Scrollbar scrollbar;

    protected CraftConfirmScreenMixin(CraftConfirmMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    @Override
    public boolean ae2craftingtime$handleScreenClick(double mouseX, double mouseY, int button) {
        if (TtcDetailsClick.tryHandle(button)
                || (TtcDetailsKeyMapping.matchesMouse(button) || TtcDetailsKeyMapping.matchesResetMouse(button))
                && ae2craftingtime$handleClickedStats(mouseX, mouseY, button)) {
            return true;
        }

        return false;
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void ae2craftingtime$addTtcSortButton(CraftConfirmMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style, CallbackInfo ci) {
        ClientStats.CACHE.clear();
        ClientStatsRequests.clear();
        ae2craftingtime$ttcSortMode = ClientOptionsRuntime.current().planSort();
        if (ClientOptionsRuntime.enabled(OptionFeature.PLAN_SORT_CONTROL))
            addToLeftToolbar(new TtcSortButton(this::ae2craftingtime$cycleTtcSortMode,
                    () -> ae2craftingtime$ttcSortMode));
    }

    @SuppressWarnings("mapping")
    @ModifyArg(
            method = "drawFG",
            at = @At(
                    value = "INVOKE",
                    target = "Lappeng/client/gui/me/crafting/CraftConfirmTableRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;IILjava/util/List;I)V",
                    remap = true),
            index = 3,
            remap = false)
    private List<CraftingPlanSummaryEntry> ae2craftingtime$sortPlanByTtc(List<CraftingPlanSummaryEntry> entries) {
        return ae2craftingtime$sortedEntries(entries);
    }

    @Override
    public List<CraftingPlanSummaryEntry> ae2craftingtime$sortedEntries(List<CraftingPlanSummaryEntry> entries) {
        var sorted = TtcSort.copyPrioritizedSorted(entries, entry -> entry.getMissingAmount() > 0,
                CraftConfirmScreenMixin::ae2craftingtime$estimate, Comparator.naturalOrder(),
                ClientOptionsRuntime.enabled(OptionFeature.PLAN_SORT_CONTROL) && ae2craftingtime$ttcSortMode != 0,
                ae2craftingtime$ttcSortMode == 2);
        TimeIntegrationLog.observe("ae2craftingtime", "plan-sort");
        return sorted;
    }

    @Inject(method = "drawFG", at = @At("RETURN"), remap = false)
    private void ae2craftingtime$drawTotalTtc(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY,
            CallbackInfo ci) {
        ae2craftingtime$renderTotal(guiGraphics);
    }

    @Override
    public void ae2craftingtime$renderTotal(GuiGraphics guiGraphics) {
        // Lightning Tech fills the footer with its CPU and storage labels.
        boolean lightning = ae2craftingtime$lightningPlan();
        int y = lightning ? 9 : 178;
        if (!ClientOptionsRuntime.enabled(OptionFeature.PLAN_TOTAL)) return;
        var plan = getMenu().getPlan();
        if (plan == null) {
            return;
        }

        var estimates = new ArrayList<Optional<TtcEstimate>>();
        for (var entry : plan.getEntries()) {
            if (entry.getCraftAmount() > 0) estimates.add(ae2craftingtime$estimate(entry));
        }

        var complete = plan.getEntries().stream().noneMatch(entry -> entry.getMissingAmount() > 0);
        TimeEstimate.total(estimates, complete).ifPresent(eta -> {
            var config = ClientOptionsRuntime.current();
            int color = RowTextColor.planTotalColor(config);
            var text = TtcComponents.rowSymbolsInTextColor(
                    TtcText.totalTtc(eta).withStyle(style -> style.withColor(color)), color);
            var font = getMinecraft().font;
            var textX = lightning ? 222 - font.width(text) : 109 - font.width(text) / 2;
            var totalWidth = font.width(text);
            TtcBadge.fillRoundedRect(guiGraphics, textX - 2, y - 2, textX + totalWidth + 2,
                    y + font.lineHeight + 2, TtcBadge.BACKGROUND);
            guiGraphics.drawString(font, text, textX, y,
                    color, ClientOptionsRuntime.textShadow());
            TimeIntegrationLog.observe("ae2craftingtime", "plan-total");
        });
    }

    @Unique
    private void ae2craftingtime$cycleTtcSortMode() {
        ae2craftingtime$ttcSortMode = (ae2craftingtime$ttcSortMode + 1) % 3;
    }

    @Override
    public boolean ae2craftingtime$handleClickedStats(double mouseX, double mouseY, int button) {
        var plan = getMenu().getPlan();
        if (plan == null) {
            return false;
        }

        var entries = ae2craftingtime$sortedEntries(plan.getEntries());
        var entry = ae2craftingtime$clickedEntry(mouseX, mouseY, entries);
        if (entry == null) {
            return false;
        }

        if (entry.getCraftAmount() <= 0) {
            return false;
        }

        var key = ProfilerBridge.key(entry.getWhat());
        if (TtcDetailsKeyMapping.matchesResetMouse(button)) {
            if (!ClientOptionsRuntime.enabled(OptionFeature.RESET_HISTORY_CLICK)) return false;
            StatsChatMessages.reset(key, entry.getWhat().getDisplayName().getString());
            TimeIntegrationLog.observe("ae2craftingtime", "plan-reset");
            return true;
        }
        if (!ClientOptionsRuntime.enabled(OptionFeature.TTC_DETAILS_CLICK)) return false;
        StatsChatMessages.show(key, entry.getWhat().getDisplayName().getString(),
                AeKeyAmounts.normalize(entry.getWhat(), entry.getCraftAmount()));
        TimeIntegrationLog.observe("ae2craftingtime", "plan-details");
        return true;
    }

    @Unique
    private CraftingPlanSummaryEntry ae2craftingtime$clickedEntry(double mouseX, double mouseY,
            List<CraftingPlanSummaryEntry> entries) {
        var index = ae2craftingtime$clickedTableIndex(mouseX, mouseY);
        if (index >= 0 && index < entries.size()) {
            return entries.get(index);
        }

        var hovered = getStackUnderMouse(mouseX, mouseY);
        var hoveredKey = hovered == null ? null : ProfilerBridge.key(hovered.stack().what());
        if (hoveredKey == null) {
            return null;
        }
        for (var entry : entries) {
            if (hoveredKey.equals(ProfilerBridge.key(entry.getWhat()))) {
                return entry;
            }
        }
        return null;
    }

    @Unique
    private boolean ae2craftingtime$lightningPlan() {
        return getClass().getName().equals("com.moakiee.ae2lt.client.crafting.AE2LtCraftConfirmScreen");
    }

    @Unique
    private int ae2craftingtime$clickedTableIndex(double mouseX, double mouseY) {
        var x = (int) mouseX - getGuiLeft() - AE2CRAFTINGTIME_TABLE_X;
        boolean lightning = ae2craftingtime$lightningPlan();
        var y = (int) mouseY - getGuiTop() - (lightning ? 27 : AE2CRAFTINGTIME_TABLE_Y);
        int rows = lightning ? Math.max(1, (imageHeight - 27 - 68) / 23) : 5;
        boolean enabled = ClientOptionsRuntime.enabled(OptionFeature.PLAN_ROWS);
        var layout = NativeTableLayout.of((int) getMinecraft().getWindow().getGuiScale(),
                getMinecraft().options.forceUnicodeFont().get(),
                3, 67, 22, rows, enabled && PresentationHooks.table(false));
        return layout.entryAt(x, y, scrollbar.getCurrentScroll());
    }

    @Unique
    private static Optional<TtcEstimate> ae2craftingtime$estimate(CraftingPlanSummaryEntry entry) {
        if (entry.getCraftAmount() <= 0) {
            return Optional.empty();
        }

        var key = ProfilerBridge.key(entry.getWhat());
        var stats = ClientStats.CACHE.get(key);
        if (stats.isEmpty()) {
            ClientStatsRequests.requestBackground(key);
            return Optional.empty();
        }

        return TimeEstimate.milliseconds(AeKeyAmounts.normalize(entry.getWhat(), entry.getCraftAmount()), stats.get());
    }
}
