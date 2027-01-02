package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.menu.me.common.GridInventoryEntry;
import com.ctux.ae2craftingtime.mc1201.legacy.time.RateMenu;
import com.ctux.ae2craftingtime.mc1201.legacy.time.TimeDisplay;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MEStorageScreen.class, remap = false)
abstract class TerminalTooltip {
    @ModifyVariable(
            method = "renderGridInventoryEntryTooltip",
            at = @At("STORE"),
            ordinal = 0,
            require = 0)
    private List<Component> craftingTimeTooltip(
            List<Component> lines, PoseStack pose, GridInventoryEntry entry, int x, int y) {
        if (entry.isCraftable()
                && ((MEStorageScreen<?>) (Object) this).getMenu() instanceof RateMenu menu
                && menu.outputRates() != null) {
            lines.add(
                    TimeDisplay.label(
                            menu.outputRates()
                                    .seconds(entry.getWhat(), entry.getWhat().getAmountPerUnit())));
        }
        return lines;
    }
}
