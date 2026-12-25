package com.ctux.ae2craftingtime.mc1201;

import appeng.api.stacks.AEKey;

public interface NeoEcoGridObserver {
    void ae2craftingtime$dispatch(AEKey key, long amount);
    void ae2craftingtime$accepted(AEKey key, long amount);
    void ae2craftingtime$finished(boolean success);
}
