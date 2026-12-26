package com.ctux.ae2craftingtime.mc1201;

import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/** Shared by AE2 and Lightning Tech, which overrides the entire foreground draw. */
public interface PlanPresentation {
    List<CraftingPlanSummaryEntry> ae2craftingtime$sortedEntries(List<CraftingPlanSummaryEntry> entries);
    void ae2craftingtime$renderTotal(GuiGraphics graphics);
}
