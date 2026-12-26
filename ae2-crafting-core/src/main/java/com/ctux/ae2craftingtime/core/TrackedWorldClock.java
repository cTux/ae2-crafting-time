package com.ctux.ae2craftingtime.core;

import java.util.OptionalLong;
import java.util.function.ToLongFunction;

/** Keeps a job's world clock through a temporary grid detach, but not a server restart. */
public final class TrackedWorldClock<W> {
    private W world;
    private Object server;

    public void bind(W world, Object server) {
        this.world = world;
        this.server = world == null ? null : server;
    }

    public OptionalLong now(Object activeServer, ToLongFunction<W> gameTime) {
        if (world == null || server == null) return OptionalLong.empty();
        if (server != activeServer) {
            clear();
            return OptionalLong.empty();
        }
        return OptionalLong.of(gameTime.applyAsLong(world));
    }

    public void clear() {
        world = null;
        server = null;
    }
}
