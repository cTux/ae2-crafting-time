package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.storage.data.IAEItemStack;
import java.util.UUID;

public interface JobView {
    long ctuxAmount();

    UUID ctuxJobId();

    boolean ctuxSuspended();

    void ctuxSuspend(boolean desired);

    IAEItemStack ctuxOutput();

    IGrid ctuxGrid();
}
