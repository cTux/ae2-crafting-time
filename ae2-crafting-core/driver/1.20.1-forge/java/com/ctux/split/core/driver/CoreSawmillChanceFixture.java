package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.block.crafting.PatternProviderBlock;
import appeng.block.crafting.PushDirection;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Detects the pinned 50% sawdust recipe while a real AE2 processing job is dispatched. */
final class CoreSawmillChanceFixture implements CoreAddonFixture {
    private static final long PROMISED = 100;
    private boolean configured;
    private boolean detected;
    private boolean powered;
    private boolean processed;
    private boolean returned;
    private Object inputSlot;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = player.serverLevel();
        if (!(level.getBlockEntity(terminal.east(4)) instanceof PatternProviderBlockEntity provider)) return false;
        if (!configured) {
            CoreDriverPlatform.placeQualified(player, terminal.east(4).below(), "mekanism:precision_sawmill");
            level.setBlockAndUpdate(terminal.east(4),
                    level.getBlockState(terminal.east(4)).setValue(PatternProviderBlock.PUSH_DIRECTION, PushDirection.DOWN));
            provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeProcessingPattern(
                    new GenericStack[] { new GenericStack(AEItemKey.of(Items.ACACIA_HANGING_SIGN), 1) },
                    new GenericStack[] { new GenericStack(output(), 1),
                            new GenericStack(AEItemKey.of(Items.ACACIA_PLANKS), 2) }));
            provider.getLogic().updatePatterns();
            var stored = grid.getStorageService().getInventory();
            var inserted = stored.insert(AEItemKey.of(Items.ACACIA_HANGING_SIGN), PROMISED,
                    Actionable.MODULATE, IActionSource.ofPlayer(player));
            if (inserted != PROMISED) throw new IllegalStateException("Sawmill input was rejected");
            configured = true;
            return false;
        }
        return level.getBlockEntity(terminal.east(4).below()) != null &&
                grid.getCraftingService().isCraftable(output());
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return AEItemKey.of(CoreDriverPlatform.item("mekanism:sawdust")); }
    @Override public long amount() { return PROMISED; }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (returned) return;
        var level = player.serverLevel();
        var storage = (CraftingBlockEntity) level.getBlockEntity(terminal.west(2));
        var cluster = storage.getCluster();
        if (cluster == null) return;
        var profile = ProfilerBridge.key(ProfilerBridge.networkId(grid), output());
        var chance = ProfilerBridge.chanceOutput(cluster, profile);
        var waiting = cluster.craftingLogic.getWaitingFor(output());
        if (chance.isPresent()) {
            if (chance.getAsInt() != 5000)
                throw new IllegalStateException("Sawmill chance changed: " + chance.getAsInt());
            detected = true;
        }
        var sawmill = level.getBlockEntity(terminal.east(4).below());
        if (waiting < PROMISED) {
            drainInput(sawmill);
            return;
        }
        if (!detected) throw new IllegalStateException("Sawmill chance detector did not see the native recipe");
        if (!powered) {
            powerOneOperation(sawmill);
            powered = true;
            return;
        }
        if (!processed) {
            for (var slot : slots(sawmill))
                if (stack(slot).is(Items.ACACIA_PLANKS) && stack(slot).getCount() == 2) processed = true;
            if (!processed) return;
        }
        var inventory = grid.getStorageService().getInventory();
        var source = IActionSource.ofPlayer(player);
        if (inventory.insert(AEItemKey.of(Items.ACACIA_PLANKS), PROMISED * 2,
                Actionable.MODULATE, source) != PROMISED * 2 ||
                inventory.insert(output(), PROMISED, Actionable.MODULATE, source) != PROMISED)
            throw new IllegalStateException("Controlled sawmill outputs were rejected");
        returned = true;
    }
    @Override public void finish(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (!detected || !processed || !returned)
            throw new IllegalStateException("Sawmill chance, real recipe or returned output was not observed");
    }
    @Override public String owner() { return "mekanism/precision-sawmill-chance"; }

    private void drainInput(Object sawmill) {
        for (var slot : slots(sawmill)) {
            var value = stack(slot);
            if (value.is(Items.ACACIA_HANGING_SIGN)) {
                inputSlot = slot;
                setStack(slot, ItemStack.EMPTY);
            }
        }
    }
    private void powerOneOperation(Object sawmill) {
        if (inputSlot == null) throw new IllegalStateException("Sawmill accepted no real input slot");
        setStack(inputSlot, new ItemStack(Items.ACACIA_HANGING_SIGN));
        try {
            var energy = sawmill.getClass().getMethod("getEnergyContainer").invoke(sawmill);
            var maximum = energy.getClass().getMethod("getMaxEnergy").invoke(energy);
            var setter = Arrays.stream(energy.getClass().getMethods())
                    .filter(method -> method.getName().equals("setEnergy") && method.getParameterCount() == 1 &&
                            method.getParameterTypes()[0].isInstance(maximum)).findFirst().orElseThrow();
            setter.invoke(energy, maximum);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot power the pinned sawmill recipe", failure);
        }
    }
    private static List<?> slots(Object sawmill) {
        try {
            return (List<?>) sawmill.getClass().getMethod("getInventorySlots", Direction.class)
                    .invoke(sawmill, (Direction) null);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read sawmill inventory", failure);
        }
    }
    private static ItemStack stack(Object slot) {
        try { return (ItemStack) slot.getClass().getMethod("getStack").invoke(slot); }
        catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read sawmill slot", failure);
        }
    }
    private static void setStack(Object slot, ItemStack value) {
        try { slot.getClass().getMethod("setStack", ItemStack.class).invoke(slot, value); }
        catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot set sawmill slot", failure);
        }
    }
}
