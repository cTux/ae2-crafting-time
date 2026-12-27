package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.menu.me.common.GridInventoryEntry;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.mc1201.AeKeyAmounts;
import com.ctux.ae2craftingtime.mc1201.ClientStats;
import com.ctux.ae2craftingtime.mc1201.ClientStatsRequests;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.mc1201.TtcText;
import com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Mixin(MEStorageScreen.class)
public abstract class WirelessTerminalScreenMixin {
    private static final Set<String> TERMINAL_SCREENS = Set.of(
            "com.lhy.wcwt.client.WirelessComprehensiveWorkTerminalScreen",
            "de.mari_023.ae2wtlib.wct.WCTScreen");
    private static final Set<String> IMPORT_EXPORT_INTERFACES = Set.of(
            "com.ultramega.ae2insertexportcard.util.UpgradeInterface",
            "com.ultramega.ae2importexportcard.util.UpgradeInterface");

    // The final getWhat call starts rendering, after amounts, craftability, and the advanced serial line.
    @ModifyVariable(method = "renderGridInventoryEntryTooltip", at = @At(value = "INVOKE",
            target = "Lappeng/menu/me/common/GridInventoryEntry;getWhat()Lappeng/api/stacks/AEKey;",
            ordinal = 4), ordinal = 0, require = 0, remap = false)
    private List<Component> ae2craftingtime$appendTtc(List<Component> lines, GuiGraphicsExtractor graphics,
            GridInventoryEntry entry, int x, int y) {
        if ((!TERMINAL_SCREENS.contains(getClass().getName()) && !ae2craftingtime$hasImportExportCard())
                || !entry.isCraftable()) {
            return lines;
        }

        var result = new ArrayList<>(lines);
        var key = ProfilerBridge.key(entry.getWhat());
        ClientStatsRequests.request(key);
        ClientStats.CACHE.get(key).ifPresentOrElse(
                stats -> TimeEstimate.milliseconds(AeKeyAmounts.normalize(entry.getWhat(), 1), stats)
                        .ifPresentOrElse(eta -> result.add(TtcText.tooltipTtc(TtcText.ttc(eta))),
                                () -> result.add(TtcText.tooltipTtc(TtcText.ttcCollectingData()))),
                () -> result.add(TtcText.tooltipTtc(TtcText.ttcCollectingData())));
        TimeIntegrationLog.wireless(getClass().getName(), ae2craftingtime$hasImportExportCard());
        return result;
    }

    private boolean ae2craftingtime$hasImportExportCard() {
        for (Class<?> type = ((MEStorageScreen<?>) (Object) this).getMenu().getClass(); type != null;
                type = type.getSuperclass()) {
            for (var contract : type.getInterfaces()) {
                if (IMPORT_EXPORT_INTERFACES.contains(contract.getName())) {
                    return true;
                }
            }
        }
        return false;
    }
}
