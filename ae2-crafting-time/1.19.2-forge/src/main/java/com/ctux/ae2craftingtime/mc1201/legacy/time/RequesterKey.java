package com.ctux.ae2craftingtime.mc1201.legacy.time;

import appeng.api.stacks.AEKey;
import com.almostreliable.merequester.requester.Requests;

public final class RequesterKey {
    private RequesterKey() {}

    public static AEKey of(Requests.Request request) {
        return request.getKey();
    }
}
