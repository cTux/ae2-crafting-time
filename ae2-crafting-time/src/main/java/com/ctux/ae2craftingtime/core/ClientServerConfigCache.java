package com.ctux.ae2craftingtime.core;

/**
 * Client-thread view of Core's authenticated snapshot. Callers must treat the result as read-only.
 */
public final class ClientServerConfigCache {
    private CoreSettingsWire.Message snapshot;
    private ServerConfig config;

    public ServerConfig read(CoreSettingsWire.Message current) {
        // A revision can repeat across connections and even within a single session.
        if (current != snapshot) {
            config = current == null ? null : CoreSettingsValues.server(current.values());
            snapshot = current;
        }
        return config;
    }

    public void clear() {
        read(null);
    }
}
