package com.ctux.backport.time;

import appeng.api.storage.data.IAEItemStack;

public interface Recurrence {
    void ctuxLoop(IAEItemStack item);

    boolean ctuxRecurrent(IAEItemStack item);
}
