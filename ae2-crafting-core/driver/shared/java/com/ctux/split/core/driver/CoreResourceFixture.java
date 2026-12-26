package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.mc1201.AeKeyAmounts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Real AEKey processing job: the fixture plays the machine that returns its output. */
final class CoreResourceFixture implements CoreAddonFixture {
    private final String owner;
    private final String cellId;
    private final AEKey key;
    private boolean configured;
    private boolean returned;

    private CoreResourceFixture(String owner, String cellId, AEKey key) {
        this.owner = owner;
        this.cellId = cellId;
        this.key = key;
    }

    static CoreResourceFixture create(String caseId) {
        try {
            return switch (caseId) {
                case "botanics-mana" -> new CoreResourceFixture("appbot", "appbot:mana_storage_cell_1k",
                        (AEKey) Class.forName("appbot.ae2.ManaKey").getField("KEY").get(null));
                case "appflux-energy" -> {
                    var energyType = Class.forName("com.glodblock.github.appflux.common.me.key.type.EnergyType");
                    var fe = energyType.getField("FE").get(null);
                    var fluxKey = Class.forName("com.glodblock.github.appflux.common.me.key.FluxKey");
                    yield new CoreResourceFixture("appflux", "appflux:fe_1k_cell",
                            (AEKey) fluxKey.getMethod("of", energyType).invoke(null, fe));
                }
                case "appmek-chemical" -> {
                    var factory = Class.forName("com.ctux.split.core.driver.CoreChemicalKeyFactory");
                    yield new CoreResourceFixture("appmek", "appmek:chemical_storage_cell_1k",
                            (AEKey) factory.getDeclaredMethod("oxygen").invoke(null));
                }
                default -> throw new IllegalArgumentException("unreviewed resource case " + caseId);
            };
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new IllegalStateException("Addon resource key API is unavailable for " + caseId, failure);
        }
    }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (!(level.getBlockEntity(terminal.east(2)) instanceof DriveBlockEntity drive) ||
                !(level.getBlockEntity(terminal.east(4)) instanceof PatternProviderBlockEntity provider)) return false;
        if (!configured) {
            var inventory = drive.getInternalInventory();
            if (!inventory.getStackInSlot(1).isEmpty())
                throw new IllegalStateException("Addon resource cell slot is occupied");
            inventory.setItemDirect(1, new ItemStack(CoreDriverPlatform.item(cellId)));
            CoreDriverPlatform.resourcePattern(provider, key, amount());
            var inserted = grid.getStorageService().getInventory().insert(AEItemKey.of(Items.COBBLESTONE), 64,
                    Actionable.MODULATE, IActionSource.ofPlayer(player));
            if (inserted != 64) throw new IllegalStateException("Could not stock addon resource input");
            configured = true;
            return false;
        }
        var cell = CoreDriverPlatform.cell(drive, 1);
        if (cell == null || cell.insert(key, amount(), Actionable.SIMULATE,
                IActionSource.ofPlayer(player)) != amount()) return false;
        return grid.getCraftingService().isCraftable(key);
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }

    @Override public AEKey output() { return key; }
    @Override public long amount() { return owner.equals("appbot") ? 999 : key.getAmountPerUnit(); }
    @Override public String owner() { return owner; }

    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (returned) return;
        if (!(CoreDriverPlatform.level(player).getBlockEntity(terminal.east(4).below())
                instanceof FurnaceBlockEntity furnace) || !furnace.getItem(0).is(Items.COBBLESTONE)) return;
        if (owner.equals("appflux") && CoreDriverTarget.ID.equals("1.20.1-forge")) {
            if (!insertForgeFluxOutput(player, grid)) return;
            furnace.removeItem(0, 1);
            furnace.setChanged();
            returned = true;
            return;
        }
        furnace.removeItem(0, 1);
        furnace.setChanged();
        var inserted = grid.getStorageService().getInventory().insert(key, amount(), Actionable.MODULATE,
                IActionSource.ofPlayer(player));
        if (inserted != amount())
            throw new IllegalStateException("Addon output was not accepted by its AE2 storage cell: " + inserted);
        returned = true;
    }

    private boolean insertForgeFluxOutput(ServerPlayer player, IGrid grid) {
        try {
            var bridge = Class.forName("com.ctux.split.core.driver.CoreForgeFluxOutput");
            return (boolean) bridge.getDeclaredMethod("insert", IGrid.class, AEKey.class, long.class,
                    IActionSource.class).invoke(null, grid, key, amount(), IActionSource.ofPlayer(player));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Forge AppFlux crafting output bridge is unavailable", failure);
        }
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (key == null || owner.equals("appbot") && AeKeyAmounts.unit(key) != ProfileUnit.MANA)
            throw new IllegalStateException("Addon resource key lost its native unit");
    }
}
