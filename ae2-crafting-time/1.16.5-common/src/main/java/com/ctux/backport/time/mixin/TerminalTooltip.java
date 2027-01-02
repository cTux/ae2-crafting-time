package com.ctux.backport.time.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.client.gui.me.common.MEMonitorableScreen;
import appeng.container.me.common.GridInventoryEntry;
import com.ctux.backport.time.TimeDisplay;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MEMonitorableScreen.class, remap = false)
public abstract class TerminalTooltip {
    @ModifyVariable(
            method = "renderGridInventoryEntryTooltip",
            at = @At("STORE"),
            ordinal = 0,
            require = 0)
    private List<Component> ctuxTooltip(
            List<Component> lines, PoseStack pose, GridInventoryEntry<?> entry, int x, int y) {
        if (!entry.isCraftable() || !(entry.getStack() instanceof IAEItemStack stack)) return lines;
        var result = new ArrayList<>(lines);
        TimeDisplay.row(result, stack.asItemStackRepresentation(), 1);
        return result;
    }
}
