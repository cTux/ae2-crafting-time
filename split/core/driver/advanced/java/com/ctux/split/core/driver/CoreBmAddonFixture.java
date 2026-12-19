package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.blockentity.storage.DriveBlockEntity;
import com.edgemq.bmaddon.blockentity.BloodAltarAssemblerBlockEntity;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Native BM pattern dispatch; fixture returns the controlled altar output to AE2. */
final class CoreBmAddonFixture implements CoreAddonFixture {
    private BlockPos assemblerPos;
    private AEKey output;
    private boolean dispatched;
    private boolean returned;
    private boolean fluidCellInstalled;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (assemblerPos == null) {
            for (var direction : Direction.Plane.HORIZONTAL) {
                var pos = terminal.relative(direction, 3);
                if (level.isEmptyBlock(pos)) { assemblerPos = pos; break; }
            }
            if (assemblerPos == null) throw new IllegalStateException("No clear BM assembler location");
            CoreDriverPlatform.placeQualified(player, assemblerPos, "bmaddon:blood_altar_assembler");
            return false;
        }
        if (!(level.getBlockEntity(assemblerPos) instanceof BloodAltarAssemblerBlockEntity assembler))
            throw new IllegalStateException("BM Blood Assembler entity is missing");
        if (!assembler.getMainNode().isReady() ||
                !(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host)) return false;
        var anchor = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        var node = assembler.getMainNode().getNode();
        if (anchor == null || node == null) return false;
        if (node.getGrid() != grid) GridHelper.createConnection(anchor, node);
        if (!assembler.getMainNode().isActive() || node.getGrid() != grid) return false;
        if (!(level.getBlockEntity(terminal.east(2)) instanceof DriveBlockEntity drive)) return false;
        if (!fluidCellInstalled) {
            var inventory = drive.getInternalInventory();
            if (!inventory.getStackInSlot(2).isEmpty())
                throw new IllegalStateException("BM fluid cell slot is occupied");
            inventory.setItemDirect(2, new ItemStack(CoreDriverPlatform.item("ae2:fluid_storage_cell_1k")));
            fluidCellInstalled = true;
            return false;
        }
        if (CoreDriverPlatform.cell(drive, 2) == null) return false;
        if (output == null) {
            try {
                var installer = Class.forName("com.ctux.split.core.driver.CoreBmPattern");
                output = (AEKey) installer.getDeclaredMethod("install", IGrid.class,
                        net.minecraft.server.level.ServerLevel.class, BloodAltarAssemblerBlockEntity.class)
                        .invoke(null, grid, level, assembler);
            } catch (ReflectiveOperationException | LinkageError failure) {
                throw new IllegalStateException("BM native pattern setup failed", failure);
            }
            return false;
        }
        return grid.getCraftingService().isCraftable(output);
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return Objects.requireNonNull(output); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (returned) return;
        if (!(CoreDriverPlatform.level(player).getBlockEntity(assemblerPos)
                instanceof BloodAltarAssemblerBlockEntity assembler)) return;
        if (assembler.getActiveCraftCount() == 0) return;
        dispatched = true;
        var accepted = grid.getStorageService().getInventory().insert(output, amount(), Actionable.MODULATE,
                IActionSource.ofPlayer(player));
        if (accepted != amount()) throw new IllegalStateException("BM controlled altar output was rejected");
        returned = true;
    }
    @Override public void finish(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (!dispatched || !returned) throw new IllegalStateException("BM Blood Assembler never accepted the job");
    }
    @Override public String owner() { return "bmaddon/blood-altar-assembler"; }
}
