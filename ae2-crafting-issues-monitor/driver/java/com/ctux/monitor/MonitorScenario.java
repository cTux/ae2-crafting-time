package com.ctux.monitor.driver;

import com.ctux.monitor.*;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.PersistedCraftSample;
import com.ctux.ae2craftingtime.core.PersistedOutputSamples;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.ae2craftingtime.mc1201.ProviderHighlightClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;

final class MonitorScenario {
    private final Path output = Path.of(System.getProperty("ae2craftingtime.test.output"));
    private final BlockPos pos = new BlockPos(2, 72, 5);
    private Future<ICraftingPlan> plan;
    private CompletableFuture<Boolean> pending;
    private int stage, nextPage = 1;
    private long deadline, after;
    private boolean stopped, framed, resolved, missing;
    private final boolean m1 = Boolean.getBoolean("ae2issuesmonitor.test.m1");
    private static final String SAMPLE_ID = "minecraft:diamond";

    void tick(Minecraft mc) {
        if (stopped || mc.player == null || mc.getSingleplayerServer() == null) return;
        long now = System.currentTimeMillis();
        if (now < after) return;
        try {
            var server = mc.getSingleplayerServer();
            if (deadline == 0) {
                var world = server.getWorldPath(LevelResource.ROOT).toRealPath();
                String id = System.getProperty("ae2craftingtime.test.world");
                if (!id.matches("monitor-[a-f0-9]{12}") || !world.getFileName().toString().equals(id)
                        || !Files.readString(world.resolve(".monitor-disposable")).trim().equals(id)
                        || !world.getParent().equals(mc.gameDirectory.toPath().resolve("saves").toRealPath()))
                    throw new IllegalStateException("Expected marked disposable monitor world");
                if (Boolean.getBoolean("ae2issuesmonitor.test.reload")) stage = 14;
                GLFW.glfwMaximizeWindow(MonitorDriver.window(mc));
                deadline = now + 90000;
                after = now + 2500;
                return;
            }
            if (now > deadline) throw new IllegalStateException("Timeout at stage " + stage);
            if (pending != null) {
                if (!pending.isDone()) return;
                if (pending.join()) advance(now);
                pending = null;
                return;
            }
            if (stage == 15) {
                if (!(mc.screen instanceof MonitorScreen) || !(mc.player.containerMenu instanceof MonitorMenu menu)
                        || menu.data.get(1) != 100 || menu.data.get(3) != 10) return;
                capture(mc, "reloaded.png");
                Files.writeString(output.resolve("reload.json"), "{\"restored\":100}");
                stopped = true;
                mc.stop();
                return;
            }
            if (stage == 0 || stage == 2 || stage == 4 || stage == 5 || stage == 6 || stage == 7 || stage == 14) {
                var uuid = mc.player.getUUID();
                int step = stage;
                pending = server.submit(() -> {
                    try { return serverStep(server.getPlayerList().getPlayer(uuid), step); }
                    catch (Exception e) { throw new CompletionException(e); }
                });
                return;
            }
            if (stage == 1) {
                if (!framed) {
                    mc.player.setYRot(0);
                    mc.player.setXRot(6);
                    mc.options.hideGui = true;
                    framed = true;
                    after = now + 900;
                    return;
                }
                capture(mc, "block.png");
                checkSearch(mc);
            } else if (stage == 3) {
                if (!(mc.screen instanceof MonitorScreen) || !(mc.player.containerMenu instanceof MonitorMenu empty) || empty.data.get(1) != 0) return;
                capture(mc, "empty.png");
                mc.player.closeContainer();
            } else if (stage == 12) {
                if (mc.screen != null || ProviderHighlightClient.renderBeams().stream()
                        .noneMatch(beam -> beam.position().equals(pos.east(2)))) return;
                capture(mc, "highlight.png");
            } else if (stage == 13) {
                Files.writeString(output.resolve("result.json"), "{\"pass\":true,\"realJob\":true,\"seededHistory\":true,\"pages\":10}");
                stopped = true;
                mc.stop();
                return;
            } else {
                if (!(mc.screen instanceof MonitorScreen) || !(mc.player.containerMenu instanceof MonitorMenu menu)) return;
                if (stage == 8) {
                    if (menu.data.get(1) != 100 || menu.data.get(3) != 10) return;
                    capture(mc, "latest.png");
                    click(mc, menu, 275, 220);
                } else if (stage == 9) {
                    if (menu.data.get(0) != nextPage || menu.data.get(3) != 10) return;
                    if (nextPage < 9) {
                        nextPage++;
                        click(mc, menu, 275, 220);
                        after = now + 300;
                        return;
                    }
                    capture(mc, "oldest.png");
                    click(mc, menu, 45, 8);
                } else if (stage == 10) {
                    if (menu.data.get(2) != 1 || menu.data.get(3) < 1) return;
                    capture(mc, "active.png");
                    click(mc, menu, 70, 8);
                } else if (stage == 11) {
                    if (!resolved) {
                        if (menu.data.get(2) != 2 || menu.data.get(1) != 99) return;
                        capture(mc, "resolved.png");
                        var screen = (MonitorScreen) mc.screen;
                        if (screen.press(80, 42 + 4 * 18) || screen.press(274, 42 + 4 * 18))
                            throw new IllegalStateException("Information row accepted a click");
                        // A saved hint whose provider is now missing still needs click-time validation.
                        click(mc, menu, 80, 42 + 2 * 18);
                        resolved = true;
                        after = now + 950;
                        return;
                    }
                    if (!missing) {
                        if (menu.data.get(MonitorMenu.UNAVAILABLE) == 0) return;
                        capture(mc, "unavailable.png");
                        click(mc, menu, 20, 8);
                        missing = true;
                        after = now + 950;
                        return;
                    }
                    if (menu.data.get(2) != 0 || menu.data.get(0) != 0) return;
                    click(mc, menu, 80, 42);
                }
            }
            advance(now);
        } catch (Exception e) {
            stopped = true;
            e.printStackTrace();
            try { Files.writeString(output.resolve("failure.txt"), "Stage " + stage + ": " + e); }
            catch (Exception ignored) { e.printStackTrace(); }
            mc.stop();
        }
    }

    private void capture(Minecraft mc, String name) throws java.io.IOException {
        var window = mc.getWindow();
        Files.writeString(output.resolve(name.replace(".png", ".json")),
                "{\"scale\":" + window.getGuiScale() + ",\"width\":" + window.getGuiScaledWidth()
                        + ",\"height\":" + window.getGuiScaledHeight() + "}");
        MonitorDriver.capture(mc, output.resolve(name));
    }

    private void checkSearch(Minecraft mc) throws Exception {
        CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), false, mc.level.registryAccess());
        boolean creative = containsMonitor(CreativeModeTabs.searchTab().getDisplayItems());
        boolean jei = Boolean.getBoolean("ae2issuesmonitor.test.jei");
        boolean found = jei && searchJei();
        Files.writeString(output.resolve("search.txt"), "creative=" + creative + " jei=" + (jei ? found : "skipped"));
        if (!creative || (jei && !found)) throw new IllegalStateException("Missing ME Crafting Issues Monitor in search");
    }

    private static boolean containsMonitor(java.util.Collection<?> stacks) {
        var item = MonitorMod.item("ae2issuesmonitor:monitor");
        return stacks.stream().anyMatch(value -> value instanceof ItemStack stack && stack.is(item)
                && stack.getHoverName().getString().equals("ME Crafting Issues Monitor"));
    }

    // Only the focused Forge profile supplies JEI. Keep its runtime out of the base driver classpath.
    private static boolean searchJei() throws ReflectiveOperationException {
        var runtime = Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
        var filter = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getIngredientFilter").invoke(runtime);
        var api = Class.forName("mezz.jei.api.runtime.IIngredientFilter");
        var set = api.getMethod("setFilterText", String.class);
        var previous = api.getMethod("getFilterText").invoke(filter);
        try {
            set.invoke(filter, "crafting issues monitor");
            return containsMonitor((java.util.Collection<?>) api.getMethod("getFilteredItemStacks").invoke(filter));
        } finally {
            set.invoke(filter, previous);
        }
    }

    private void advance(long now) throws java.io.IOException {
        Files.writeString(output.resolve("stage.txt"), Integer.toString(++stage));
        after = now + (stage == 1 ? 3500 : 950);
    }

    private static void click(Minecraft mc, MonitorMenu menu, int x, int y) {
        int action = MonitorView.hit(menu, x, y);
        if (action < 0) throw new IllegalStateException("Missing monitor action");
        ((MonitorScreen) mc.screen).press(x, y);
    }

    private boolean serverStep(ServerPlayer player, int step) throws Exception {
        var level = (ServerLevel) player.level();
        if (step == 0) {
            for (var at : BlockPos.betweenClosed(pos.offset(-9, -2, -7), pos.offset(9, 6, 9)))
                level.setBlockAndUpdate(at, at.getY() == pos.getY() - 2
                        ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            MonitorDriver.daylight(level);
            player.teleportTo(2.5, 71, 1.5);
            place(level, pos, "ae2issuesmonitor:monitor");
            for (int offset : new int[] {-1, 1})
                PartHelper.setPart(level, pos.east(offset), null, player, AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT));
            place(level, pos.west(2), "ae2:16k_crafting_storage");
            place(level, pos.east(2), "ae2:pattern_provider");
            level.setBlockAndUpdate(pos.east(2).south(), Blocks.CHEST.defaultBlockState());
            place(level, pos.south(), "ae2:drive");
            place(level, pos.below(), "ae2:creative_energy_cell");
            place(level, pos.offset(6, 0, 6), "ae2issuesmonitor:monitor");
            return true;
        }
        var monitor = (MonitorEntity) level.getBlockEntity(pos);
        var grid = monitor.node.getGrid();
        if (grid == null || !monitor.node.isActive()) return false;
        var history = IssueService.history(grid);
        var cpu = (CraftingBlockEntity) level.getBlockEntity(pos.west(2));
        if (step == 14) {
            Files.writeString(output.resolve("restore-count.txt"), Integer.toString(history.snapshot().size()));
            if (history.snapshot().size() != 100 || history.snapshot().stream()
                    .noneMatch(e -> e.fault().output().equals("ae2:printed_silicon"))) return false;
            if (m1) recordM1(player, "restored");
            MonitorHost.open(player, pos);
        } else if (step == 2 || step == 7) {
            if (step == 2) {
                // The front of an ME Drive does not expose a cable connection.
                var drive = (DriveBlockEntity) level.getBlockEntity(pos.south());
                if (drive.getMainNode().getGrid() != grid) {
                    appeng.api.networking.GridHelper.createConnection(monitor.node.getNode(), drive.getMainNode().getNode());
                    return false;
                }
            }
            if (step == 7 && history.page(IssueHistory.Filter.ACTIVE, 0).total() == 0) return false;
            if (step == 7 && m1) recordM1(player, "before-stop");
            var other = (MonitorEntity) level.getBlockEntity(pos.offset(6, 0, 6));
            if (!IssueService.history(other.node.getGrid()).snapshot().isEmpty()) throw new IllegalStateException("Grid leak");
            if (step == 7) {
                var id = history.snapshot().get(0).id();
                if (com.ctux.ae2craftingtime.api.NetworkDiagnostics.highlight(player, id)
                        || com.ctux.ae2craftingtime.api.NetworkDiagnostics.page(player, IssueHistory.Filter.ALL, 0).total() != 0)
                    throw new IllegalStateException("Access without open monitor");
            }
            MonitorHost.open(player, pos);
        } else if (step == 4) {
            seed(history, level.getGameTime());
            if (m1) {
                MonitorDriver.savedData(level).updateSamples(List.of(new PersistedOutputSamples(
                        new ProfileKey(SAMPLE_ID), ProfileUnit.ITEM, List.of(new PersistedCraftSample(4, 60)))));
                player.getInventory().setItem(0, new ItemStack(MonitorMod.item("ae2issuesmonitor:monitor")));
                player.getInventory().setItem(1, MonitorDriver.guide());
            }
            var drive = (DriveBlockEntity) level.getBlockEntity(pos.south());
            drive.getInternalInventory().setItemDirect(0, new ItemStack(MonitorMod.item("ae2:item_storage_cell_4k")));
            if (!cpu.isFormed()) {
                var calculator = new appeng.me.cluster.implementations.CraftingCPUCalculator(cpu);
                var at = pos.west(2);
                calculator.updateBlockEntities(calculator.createCluster(level, at, at), level, at, at);
            }
            var provider = (PatternProviderBlockEntity) level.getBlockEntity(pos.east(2));
            provider.getLogic().getPatternInv().setItemDirect(0, MonitorDriver.pattern(
                    new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1), new GenericStack(AEItemKey.of(Items.DIAMOND), 1)));
        } else if (step == 5) {
            if (cpu.getCluster() == null || !cpu.getCluster().isActive()) {
                Files.writeString(output.resolve("waiting.txt"), "CPU not formed or offline");
                return false;
            }
            if (!grid.getCraftingService().isCraftable(AEItemKey.of(Items.DIAMOND))) {
                Files.writeString(output.resolve("waiting.txt"), "Pattern unavailable");
                return false;
            }
            var inventory = grid.getStorageService().getInventory();
            if (inventory.insert(AEItemKey.of(Items.COBBLESTONE), 64, Actionable.MODULATE, IActionSource.empty()) < 4)
                throw new IllegalStateException("Drive did not accept cobblestone");
            plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(cpu),
                    AEItemKey.of(Items.DIAMOND), 4, CalculationStrategy.REPORT_MISSING_ITEMS);
        } else if (step == 6) {
            if (!plan.isDone()) return false;
            level.setBlockAndUpdate(pos.east(2).south(), Blocks.AIR.defaultBlockState());
            var result = grid.getCraftingService().submitJob(plan.get(), null, cpu.getCluster(), false, IActionSource.ofMachine(cpu));
            if (!result.successful()) throw new IllegalStateException("Job failed " + result);
        }
        return true;
    }

    private static void place(ServerLevel level, BlockPos pos, String id) {
        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Block.byItem(MonitorMod.item(id)).defaultBlockState());
    }

    private void recordM1(ServerPlayer player, String phase) throws Exception {
        var level = (ServerLevel) player.level();
        var monitor = level.getBlockEntity(pos) instanceof MonitorEntity;
        var inventoryMonitor = player.getInventory().getItem(0).is(MonitorMod.item("ae2issuesmonitor:monitor"));
        var guideStack = player.getInventory().getItem(1);
        var guideIdentity = MonitorDriver.guideIdentity(guideStack);
        var guideValid = MonitorDriver.guideValid(guideStack);
        var sample = MonitorDriver.savedData(level).samples().stream().anyMatch(s ->
                s.key().outputId().equals(SAMPLE_ID) && s.unit() == ProfileUnit.ITEM
                        && s.samples().contains(new PersistedCraftSample(4, 60)));
        var grid = ((MonitorEntity) level.getBlockEntity(pos)).node.getGrid();
        var incidents = IssueService.history(grid).snapshot();
        var active = incidents.stream().filter(IssueHistory.Entry::active).count();
        var activeIdFile = level.getServer().getWorldPath(LevelResource.ROOT).resolve(".m1-active-id");
        boolean originalResolved;
        if (phase.equals("before-stop")) {
            var original = incidents.stream().filter(IssueHistory.Entry::active).findFirst()
                    .orElseThrow(() -> new IllegalStateException("M1 active incident missing"));
            Files.writeString(activeIdFile, original.id().toString());
            originalResolved = false;
        } else {
            var originalId = java.util.UUID.fromString(Files.readString(activeIdFile).trim());
            originalResolved = incidents.stream().anyMatch(e -> e.id().equals(originalId) && !e.active());
        }
        if (!monitor || !inventoryMonitor || !sample || !guideValid
                || incidents.size() != 100 || (phase.equals("before-stop") && active == 0)
                || (phase.equals("restored") && !originalResolved))
            throw new IllegalStateException("M1 state mismatch at " + phase);
        Files.writeString(output.resolve("m1-" + phase + ".txt"),
                "monitorBlock=" + monitor + "\nmonitorInventory=" + inventoryMonitor + "\n"
                        + "sample=" + SAMPLE_ID + ",ITEM,4,60=" + sample + "\n"
                        + "guide=" + guideIdentity + "\nincidents=" + incidents.size() + "\nactive=" + active
                        + "\noriginalActiveResolved=" + originalResolved + "\n");
    }

    private void seed(IssueHistory history, long now) {
        var items = List.of("ae2:logic_processor", "ae2:printed_silicon", "ae2:fluix_crystal", "minecraft:gold_ingot",
                "ae2:calculation_processor", "ae2:engineering_processor", "minecraft:glass", "ae2:basic_card",
                "minecraft:redstone", "ae2:certus_quartz_crystal");
        for (int i = 100; i >= 0; i--) {
            var fault = new IssueHistory.Fault(items.get(i % 10), MonitorMenu.REASONS[i % 8]);
            var hint = i == 2 ? pos.above(3) : pos.east(2);
            history.poll(this, now - (i + 1) * 750L, List.of(fault),
                    key -> new IssueHistory.Detail(key.output(), "minecraft:overworld",
                            key.reason().equals("NO_PROVIDER") ? List.of() : List.of(hint.asLong())));
            history.finish(this);
        }
    }
}
