package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import appeng.api.networking.security.IActionHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import com.ctux.ae2craftingtime.mc1201.legacy.time.OutputRates;
import com.ctux.ae2craftingtime.mc1201.legacy.time.RateMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(
        targets = {
            "appeng.menu.me.common.MEStorageMenu",
            "com.almostreliable.merequester.requester.abstraction.AbstractRequesterMenu"
        },
        remap = false)
abstract class MenuRates implements RateMenu {
    @Unique
    @GuiSync(1193)
    public OutputRates craftingTimeRates = OutputRates.INITIAL;

    @Override
    public void refreshRates() {
        if (((AEBaseMenu) (Object) this).getTarget() instanceof IActionHost host) {
            var node = host.getActionableNode();
            craftingTimeRates =
                    node == null ? OutputRates.INITIAL : OutputRates.collect(node.getGrid());
        }
    }

    @Override
    public OutputRates outputRates() {
        return craftingTimeRates;
    }
}
