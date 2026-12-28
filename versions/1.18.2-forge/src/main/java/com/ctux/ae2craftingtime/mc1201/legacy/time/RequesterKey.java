package com.ctux.ae2craftingtime.mc1201.legacy.time;

import appeng.api.stacks.AEKey;
import com.almostreliable.merequester.requester.Requests;

public final class RequesterKey {
    private RequesterKey() {}

    public static AEKey of(Requests.Request request) {
        // The per-request getter is private in ME Requester 1.1.2.
        var host = request.getRequesterReference();
        return host == null ? null : host.getRequests().getKey(request.getIndex());
    }
}
