package com.ctux.backport.time;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ThroughputNumbers;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.JobView;
import com.ctux.backport.core.Settings;
import com.ctux.backport.time.mixin.PlanAccess;
import com.ctux.backport.time.mixin.StatusAccess;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class RowAction {
    private static final Map<ServerPlayer, Integer> last = new WeakHashMap<>();
    private final int menu;
    private final Item item;
    private final boolean reset;
    private java.util.UUID locate;

    static RowAction locate(int menu, Item item, java.util.UUID id) {
        RowAction action = new RowAction(menu, item, false);
        action.locate = id;
        return action;
    }

    public RowAction(int menu, Item item, boolean reset) {
        this.menu = menu;
        this.item = item;
        this.reset = reset;
    }

    RowAction(FriendlyByteBuf buf) {
        this(buf.readVarInt(), Registry.ITEM.byId(buf.readVarInt()), buf.readBoolean());
        if (buf.readBoolean()) locate = buf.readUUID();
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(menu);
        buf.writeVarInt(Registry.ITEM.getId(item));
        buf.writeBoolean(reset);
        buf.writeBoolean(locate != null);
        if (locate != null) buf.writeUUID(locate);
    }

    public void apply(ServerPlayer player) {
        if (player == null
                || player.isSpectator()
                || player.containerMenu.containerId != menu
                || !player.containerMenu.stillValid(player)
                || player.tickCount - last.getOrDefault(player, -40) < 40) return;
        IGrid grid;
        if (player.containerMenu instanceof PlanAccess plan) grid = plan.ctuxGrid();
        else if (player.containerMenu instanceof StatusAccess status && status.ctuxCpu() != null)
            grid = ((JobView) (Object) status.ctuxCpu()).ctuxGrid();
        else return;
        if (grid == null || !Timing.allowed(player, grid)) return;
        var timing = Timing.capture(player);
        if (timing == null) return;
        if (locate != null) {
            if (!reset
                    && item == timing.blocked
                    && locate.equals(timing.incident)
                    && ProviderLocate.border(player, grid, locate))
                last.put(player, player.tickCount);
            return;
        }
        if (!timing.rates.containsKey(item)) return;
        var history = NetworkHistory.of(grid);
        var key =
                new ProfileKey(NetworkHistory.network(grid), Registry.ITEM.getKey(item).toString());
        var stats = history.recipes.stats(key).orElse(null);
        if (stats == null) return;
        boolean chat = Settings.enabled(OptionFeature.SHOW_CHAT_MESSAGES);
        var name = new ItemStack(item).getHoverName();
        if (reset) {
            if (!history.reset(key)) return;
            if (chat)
                player.displayClientMessage(
                        new TranslatableComponent("ae2craftingtime.reset", name), false);
        } else if (chat) {
            var message =
                    new TranslatableComponent(
                            "ae2craftingtime.details",
                            name,
                            stats.usedSampleCount(),
                            stats.sampleCount(),
                            TimeEstimate.formatSampleTicks(stats.averageTicksPerUnit().orElse(0))
                                    .orElse("?"),
                            TimeEstimate.formatSampleTicks(stats.latestTicksPerUnit().orElse(0))
                                    .orElse("?"),
                            ThroughputNumbers.full(stats.amountPerSecond()));
            player.getServer()
                    .getPlayerList()
                    .broadcastMessage(message, ChatType.SYSTEM, player.getUUID());
        }
        last.put(player, player.tickCount);
    }
}
