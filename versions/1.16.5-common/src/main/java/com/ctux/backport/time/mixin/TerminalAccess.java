package com.ctux.backport.time.mixin;

import appeng.api.storage.IMEMonitor;
import appeng.container.me.common.MEMonitorableContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = MEMonitorableContainer.class, remap = false)
public interface TerminalAccess {
    @Accessor("monitor")
    IMEMonitor<?> ctuxMonitor();
}
