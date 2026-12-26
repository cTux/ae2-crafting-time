package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.mc1201.net.ProviderHighlightCodec;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side only. Answers a double-click locate request from the crafting
 * CPU screen: resolves the clicking player's open CPU scope and grid,
 * requires job ownership, resolves live provider positions, and hands the
 * highlight to the loader sender. Anything unresolvable answers the same
 * expiry notice as a stale chat link. No locate records are involved: unlike
 * the async chat link, this request is answered immediately.
 */
public final class ProviderLocateServer {
    public static void locate(ServerPlayer player, String outputId,
            BiConsumer<ServerPlayer, ProviderHighlightCodec.Highlight> sender) {
        if (player == null || sender == null) {
            return;
        }
        var result = CoreLocateOperation.locate(player, outputId);
        if (result == null && player != null) {
            var legacy = StatsRequestContext.current(player);
            result = CoreLocateOperation.locate(player, outputId, legacy.grid(), legacy.craftingCpu());
        }
        if (result == null) {
            expired(player);
            return;
        }
        sender.accept(player, new ProviderHighlightCodec.Highlight(result.networkId(), result.dimension(), result.positions(),
                result.outputId(), ProviderLocateCommand.HIGHLIGHT_SECONDS));
        player.sendSystemMessage(DelayedChatText.highlightingMessage(
                ProviderLocateCommand.providerName(player.level(), result.positions()), result.positions(), result.dimension()));
    }

    private static void expired(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("text.ae2craftingtime.chat.delayed.expired"));
    }

    private ProviderLocateServer() {
    }
}
