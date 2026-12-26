package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.ServerOptionsWire;
import net.minecraft.server.level.ServerPlayer;

/** The engine owns options; legacy Time supplies its packet sender. */
public final class CoreOptionsDelivery {
    private static java.util.function.BiConsumer<ServerPlayer, ServerOptionsWire.Snapshot> sender =
            (player, snapshot) -> { };

    public static void install(java.util.function.BiConsumer<ServerPlayer, ServerOptionsWire.Snapshot> value) {
        sender = value;
    }
    public static void reset() { sender = (player, snapshot) -> { }; }
    public static void send(ServerPlayer player, ServerOptionsWire.Snapshot snapshot) {
        sender.accept(player, snapshot);
    }

    private CoreOptionsDelivery() { }
}
