package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.storage.data.IAEItemStack;

public interface JobView {
    long ctuxAmount();

    IAEItemStack ctuxOutput();

    IGrid ctuxGrid();
}
