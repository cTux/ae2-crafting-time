package com.ctux.ae2craftingtime.mc1201;

import net.minecraft.server.level.ServerPlayer;

/** Loader packet sender; never imports client classes on a dedicated server. */
public final class CoreSettingsDelivery {
    private static java.util.function.BiConsumer<ServerPlayer, byte[]> sender = (player, bytes) -> { };
    public static void install(java.util.function.BiConsumer<ServerPlayer, byte[]> value) {
        sender = java.util.Objects.requireNonNull(value);
    }
    public static void send(ServerPlayer player, byte[] bytes) { sender.accept(player, bytes); }
    public static void clear() { sender = (player, bytes) -> { }; }
    private CoreSettingsDelivery() { }
}
