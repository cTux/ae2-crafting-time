package com.ctux.monitor;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.util.AEPartLocation;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;

public final class MonitorMenu extends AbstractContainerMenu {
    static final int STRIDE = 6, UNAVAILABLE = 4 + 10 * STRIDE;
    static final String[] REASONS = {
        "DELAYED",
        "NO_SPACE",
        "NO_CHANNEL",
        "NO_TARGET",
        "NO_PROVIDER",
        "NO_POWER",
        "LOCKED",
        "INPUT_BLOCKED"
    };
    final SimpleContainerData data = new SimpleContainerData(UNAVAILABLE + 1);
    private final BlockPos pos;
    private final IGrid grid;
    private final Player owner;
    private final UUID[] visible = new UUID[IssueHistory.PAGE_SIZE];
    private IssueHistory.Filter filter = MonitorLayout.TABS.get(0);

    public MonitorMenu(int id, Inventory inv) {
        this(id, inv, null, null);
    }

    MonitorMenu(int id, Inventory inv, BlockPos pos, IGrid grid) {
        super(MonitorMod.menu(), id);
        this.owner = inv.player;
        this.pos = pos;
        this.grid = grid;
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner
                && (player.level.isClientSide
                        || (grid != null && MonitorBlock.grid(player, pos) == grid));
    }

    boolean located(int row) {
        return (data.get(4 + row * STRIDE + 3) & 2) != 0;
    }

    @Override
    public void broadcastChanges() {
        if (grid != null && stillValid(owner) && owner.containerMenu == this) refresh(data.get(0));
        super.broadcastChanges();
    }

    private void refresh(int index) {
        var page =
                NetworkHistory.of(grid)
                        .incidents
                        .history(NetworkHistory.network(grid))
                        .window(filter, index);
        data.set(0, page.index());
        data.set(1, page.total());
        data.set(2, filter.ordinal());
        data.set(3, page.rows().size());
        Arrays.fill(visible, null);
        int off = 4;
        for (var row : page.rows()) {
            int id = Item.getId(Registry.ITEM.get(new ResourceLocation(row.fault().output())));
            data.set(off, id & 65535);
            data.set(off + 1, id >>> 16);
            data.set(off + 2, Arrays.asList(REASONS).indexOf(row.fault().reason()) + 1);
            visible[(off - 4) / STRIDE] = row.id();
            data.set(
                    off + 3, (row.active() ? 1 : 0) | (row.detail().positions().isEmpty() ? 0 : 2));
            long age = Math.max(0, (owner.level.getGameTime() - row.tick()) / 20);
            data.set(off + 4, (int) age & 65535);
            data.set(off + 5, (int) (age >>> 16));
            off += STRIDE;
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (grid == null || !stillValid(player) || player.containerMenu != this) return false;
        data.set(UNAVAILABLE, 0);
        int index = button - data.get(0);
        if (button >= 0
                && button < 100
                && index >= 0
                && index < visible.length
                && visible[index] != null
                && player instanceof ServerPlayer viewer) {
            var level = (ServerLevel) player.level;
            boolean located =
                    NetworkHistory.of(grid)
                            .incidents
                            .history(NetworkHistory.network(grid))
                            .locate(
                                    viewer,
                                    visible[index],
                                    level.dimension().location().toString(),
                                    packed -> {
                                        BlockPos target = BlockPos.of(packed);
                                        if (!level.hasChunkAt(target)
                                                || !(level.getBlockEntity(target)
                                                        instanceof IGridHost host)) return false;
                                        var node = host.getGridNode(AEPartLocation.INTERNAL);
                                        return node != null && node.getGrid() == grid;
                                    },
                                    (recipient, target) -> {
                                        for (long packed : target.positions()) {
                                            BlockPos p = BlockPos.of(packed);
                                            level.sendParticles(
                                                    recipient,
                                                    ParticleTypes.END_ROD,
                                                    true,
                                                    p.getX() + 0.5,
                                                    p.getY() + 0.6,
                                                    p.getZ() + 0.5,
                                                    32,
                                                    0.45,
                                                    0.45,
                                                    0.45,
                                                    0.01);
                                            recipient.displayClientMessage(
                                                    new TextComponent(
                                                            p.getX() + ", " + p.getY() + ", "
                                                                    + p.getZ()),
                                                    true);
                                        }
                                    });
            data.set(UNAVAILABLE, located ? 0 : 1);
        } else if (button >= 100 && button < 103) {
            filter = IssueHistory.Filter.values()[button - 100];
            refresh(0);
        } else if (button >= MonitorLayout.SCROLL
                && button - MonitorLayout.SCROLL <= MonitorLayout.scroll(data.get(1)).max()) {
            refresh(button - MonitorLayout.SCROLL);
        } else return false;
        return true;
    }
}
