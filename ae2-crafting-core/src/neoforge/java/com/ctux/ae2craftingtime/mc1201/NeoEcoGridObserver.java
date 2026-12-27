package com.ctux.ae2craftingtime.mc1201;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;

public interface NeoEcoGridObserver {
    default void ae2craftingtime$dispatchBatch(IPatternDetails pattern, long count) {
        if (count <= 0) return;
        for (var output : pattern.getOutputs()) {
            if (output.amount() <= 0) continue;
            long amount = output.amount() > Long.MAX_VALUE / count ? Long.MAX_VALUE : output.amount() * count;
            ae2craftingtime$dispatch(output.what(), amount);
        }
    }

    void ae2craftingtime$dispatch(AEKey key, long amount);
    void ae2craftingtime$accepted(AEKey key, long amount);
    void ae2craftingtime$finished(boolean success);
}
