package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.storage.data.IAEItemStack;

public interface JobView {
    long ctuxAmount();

    java.util.UUID ctuxJobId();

    boolean ctuxSuspended();

    void ctuxSuspend(boolean desired);

    IAEItemStack ctuxOutput();

    IGrid ctuxGrid();
}
