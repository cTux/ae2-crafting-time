package com.ctux.backport.time;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.util.AEPartLocation;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class ProviderLocate {
    private static final Map<ServerPlayer, Map<UUID, WeakReference<IGrid>>> records =
            new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> last = new WeakHashMap<>();

    static void warn(ServerPlayer player, IGrid grid, IssueHistory.Entry incident, boolean chat) {
        var ids = records.computeIfAbsent(player, p -> new LinkedHashMap<>());
        if (ids.size() >= 100) ids.remove(ids.keySet().iterator().next());
        ids.put(incident.id(), new WeakReference<>(grid));
        TimeMod.send(
                player,
                new DelayNotice(
                        incident.id(),
                        incident.fault().output(),
                        incident.detail().dimension(),
                        incident.detail().positions(),
                        chat,
                        DelayNotice.PLATE));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var record =
                Commands.argument("record", StringArgumentType.word())
                        .executes(
                                ctx -> {
                                    var player = ctx.getSource().getPlayerOrException();
                                    String text = StringArgumentType.getString(ctx, "record");
                                    UUID id;
                                    try {
                                        id = UUID.fromString(text);
                                    } catch (IllegalArgumentException invalid) {
                                        return 0;
                                    }
                                    return locate(player, id) ? 1 : 0;
                                });
        dispatcher.register(
                Commands.literal("ae2craftingtime").then(Commands.literal("locate").then(record)));
    }

    public static boolean locate(ServerPlayer player, UUID id) {
        if (player.isSpectator() || player.tickCount - last.getOrDefault(player, -20) < 10)
            return false;
        var ids = records.get(player);
        if (ids == null || !ids.containsKey(id)) return false;
        IGrid grid = ids.get(id).get();
        if (grid == null || grid.getPivot() == null || !Timing.allowed(player, grid)) return false;
        last.put(player, player.tickCount);
        return highlight(player, grid, id, DelayNotice.BEAM);
    }

    static boolean border(ServerPlayer player, IGrid grid, UUID id) {
        return highlight(player, grid, id, DelayNotice.BORDER);
    }

    private static boolean highlight(ServerPlayer player, IGrid grid, UUID id, int mode) {
        return NetworkHistory.of(grid)
                .incidents
                .history(NetworkHistory.network(grid))
                .locate(
                        player,
                        id,
                        player.level.dimension().location().toString(),
                        packed -> {
                            var pos = BlockPos.of(packed);
                            if (!player.level.hasChunkAt(pos)
                                    || !(player.level.getBlockEntity(pos) instanceof IGridHost host)
                                    || !(host instanceof ICraftingProvider)) return false;
                            var node = host.getGridNode(AEPartLocation.INTERNAL);
                            return node != null && node.getGrid() == grid;
                        },
                        (recipient, target) ->
                                TimeMod.send(
                                        recipient,
                                        new DelayNotice(
                                                id,
                                                target.output(),
                                                target.dimension(),
                                                target.positions(),
                                                false,
                                                mode)));
    }

    private ProviderLocate() {}
}
