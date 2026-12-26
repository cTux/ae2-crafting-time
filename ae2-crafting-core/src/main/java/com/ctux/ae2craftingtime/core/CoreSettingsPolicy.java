package com.ctux.ae2craftingtime.core;

/** Server-side authorization and revision decision; caller supplies authenticated authority. */
public final class CoreSettingsPolicy {
    public enum Decision { ACCEPT, DENIED, STALE }
    public static Decision decide(boolean authorized, int currentRevision, int submittedRevision) {
        if (!authorized) return Decision.DENIED;
        if (submittedRevision != currentRevision) return Decision.STALE;
        return Decision.ACCEPT;
    }
    private CoreSettingsPolicy() { }
}
