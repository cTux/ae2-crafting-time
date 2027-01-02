package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.storage.data.IAEItemStack;
import com.ctux.ae2craftingtime.core.CraftingJobEstimate;
import java.util.UUID;

public interface JobView {
    CraftingJobEstimate ctuxPrediction();

    long ctuxAmount();

    boolean ctuxNoSpace();

    int ctuxChance(IAEItemStack stack);

    boolean ctuxWaiting(IAEItemStack stack);

    UUID ctuxJobId();

    boolean ctuxSuspended();

    void ctuxSuspend(boolean desired);

    IAEItemStack ctuxOutput();

    IGrid ctuxGrid();
}
