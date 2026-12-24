package com.ctux.monitor;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.api.NetworkDiagnostics;
import com.ctux.ae2craftingtime.core.IssueHistory.Filter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Vanilla menu synchronization keeps IDs and target coordinates on the server. */
public final class MonitorMenu extends AbstractContainerMenu implements NetworkDiagnostics.Monitor {
    public static final String[] REASONS = {"DELAYED", "NO_SPACE", "NO_CHANNEL", "NO_TARGET", "NO_PROVIDER",
            "NO_POWER", "LOCKED", "INPUT_BLOCKED"};
    static final int STRIDE = 6;
    public static final int UNAVAILABLE = 4 + 10 * STRIDE;
    public final SimpleContainerData data = new SimpleContainerData(UNAVAILABLE + 1);
    private final MonitorEntity monitor;
    private final IGrid grid;
    private final Player owner;
    private NetworkDiagnostics.Page shown;
    private Filter filter = Filter.ALL;

    public MonitorMenu(int id, Inventory inv) {
        this(id, inv, null);
    }

    MonitorMenu(int id, Inventory inv, MonitorEntity monitor) {
        super(MonitorMod.menu(), id);
        this.monitor = monitor;
        this.owner = inv.player;
        this.grid = monitor == null ? null : monitor.node.getGrid();
        addDataSlots(data);
    }

    @Override public IGrid authorizedGrid(ServerPlayer viewer) {
        return viewer == owner && viewer.containerMenu == this && stillValid(viewer) ? grid : null;
    }

    @Override public boolean stillValid(Player player) {
        return monitor == null ? player.level().isClientSide() :
                grid != null && monitor.canUse(player) && monitor.node.getGrid() == grid;
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override public void broadcastChanges() {
        if (shown == null && owner instanceof ServerPlayer viewer && authorizedGrid(viewer) != null) {
            show(viewer, 0);
        }
        super.broadcastChanges();
    }

    boolean located(int row) {
        return (data.get(4 + row * STRIDE + 3) & 2) != 0;
    }

    private void show(ServerPlayer viewer, int index) {
        shown = NetworkDiagnostics.window(viewer, filter, index);
        data.set(UNAVAILABLE, 0);
        data.set(0, shown.index());
        data.set(1, shown.total());
        data.set(2, filter.ordinal());
        data.set(3, shown.rows().size());
        int start = 4;
        for (var row : shown.rows()) {
            int item = BuiltInRegistries.ITEM.getId(MonitorMod.item(row.output()));
            data.set(start, item & 65535);
            data.set(start + 1, item >>> 16);
            data.set(start + 2, java.util.Arrays.asList(REASONS).indexOf(row.reason()) + 1);
            data.set(start + 3, (row.active() ? 1 : 0) | (row.located() ? 2 : 0));
            long age = Math.max(0, (viewer.level().getGameTime() - row.tick()) / 20);
            data.set(start + 4, (int) age & 65535);
            data.set(start + 5, (int) (age >>> 16));
            start += STRIDE;
        }
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer viewer) || authorizedGrid(viewer) == null || shown == null) return false;
        // Older vanilla packets decode the button as a signed byte.
        if (button >= -128 && button < 0) button += 256;
        if (button >= 100 && button <= 102) {
            filter = Filter.values()[button - 100];
            show(viewer, 0);
        } else if (button >= MonitorLayout.SCROLL && button <= MonitorLayout.SCROLL + MonitorLayout.scroll(shown.total()).max()) {
            show(viewer, button - MonitorLayout.SCROLL);
        } else {
            int index = button - shown.index();
            if (index < 0 || index >= shown.rows().size() || !shown.rows().get(index).located()) return false;
            if (NetworkDiagnostics.highlight(viewer, shown.rows().get(index).id())) viewer.closeContainer();
            else data.set(UNAVAILABLE, 1);
        }
        return true;
    }
}
