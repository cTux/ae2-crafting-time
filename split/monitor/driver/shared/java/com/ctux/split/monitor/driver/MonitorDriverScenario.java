package com.ctux.split.monitor.driver;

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
import appeng.core.definitions.AEItems;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.mc1201.IssueService;
import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import com.ctux.monitor.MonitorEntity;
import com.ctux.monitor.MonitorHost;
import com.ctux.monitor.MonitorMenu;
import com.ctux.monitor.MonitorMod;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Real AE2 craft and Monitor menu fixture on the marked disposable world only. */
public final class MonitorDriverScenario {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2issuesmonitordriver");
    private static final boolean ACTIVE = "monitor-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static final String CASE = System.getProperty("ae2issuesmonitor.test.case", "");
    private static final BlockPos POS = new BlockPos(2, 72, 5);
    private static final UUID BETA = UUID.fromString("0023ed57-716f-3ea0-9c42-9f2240aeac6e");
    private static MinecraftServer activeServer;
    private static Future<ICraftingPlan> plan;
    private static int stage;
    private static int ticks;
    private static UUID owner;
    private static final Set<UUID> COMPLETED = new java.util.HashSet<>();
    private static boolean realIncident;
    private static boolean verifiedMarker;
    private static MonitorMenu staleMenu;
    private static int privacyDeadline;

    private MonitorDriverScenario() { }

    public static void tick(MinecraftServer server) {
        if (!ACTIVE) return;
        if (activeServer != server) {
            activeServer = server;
            plan = null;
            stage = 0;
            ticks = 0;
            owner = null;
            COMPLETED.clear();
            realIncident = false;
            verifiedMarker = false;
            staleMenu = null;
            privacyDeadline = 0;
        }
        if (++ticks % 5 != 0) return;
        try {
            var world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            String name = System.getProperty("ae2craftingtime.test.world", "");
            if (!name.matches("monitor-[a-f0-9]{12}") ||
                    !world.getFileName().toString().equals(name) ||
                    !Files.readString(world.resolve(".monitor-disposable")).trim().equals(name))
                throw new IllegalStateException("Monitor driver requires the marked disposable world");
            verifiedMarker = true;
            if (!Set.of("minimal", "guide", "migration-first", "migration-restart", "privacy")
                    .contains(CASE)) throw new IllegalStateException("Unknown Monitor driver case " + CASE);
            if (CASE.equals("privacy")) privacyTick(server);
            var players = server.getPlayerList().getPlayers().stream()
                    .filter(candidate -> !MonitorConcurrentRecipientFixture.isFixture(candidate)).toList();
            if (players.isEmpty()) return;
            if (players.size() != 1) throw new IllegalStateException("One genuine client at a time is required");
            var player = players.get(0);
            if (COMPLETED.contains(player.getUUID())) return;
            if (CASE.equals("privacy") && player.getUUID().equals(BETA)) {
                inspectExisting(player, true);
                return;
            }
            if (CASE.startsWith("migration")) {
                if (ticks > 2400)
                    throw new IllegalStateException("Historical Monitor did not become available before deadline");
                inspectExisting(player, false);
                return;
            }
            if (owner == null) owner = player.getUUID();
            if (!owner.equals(player.getUUID())) return;
            runFresh(player);
        } catch (Exception error) {
            LOG.error("MONITOR_ENGINE SERVER_FAIL case={} stage={}", CASE, stage, error);
            writeFailure(error.toString());
            if (MonitorConcurrentRecipientFixture.active()) MonitorConcurrentRecipientFixture.cleanup();
            if (verifiedMarker && CASE.startsWith("migration")) Runtime.getRuntime().halt(75);
            stage = -1;
        }
    }

    private static void privacyTick(MinecraftServer server) throws Exception {
        var control = Path.of(System.getProperty("ae2craftingtime.test.control", ""));
        if (control.toString().isEmpty()) throw new IllegalStateException("Privacy control directory is required");
        if (!MonitorConcurrentRecipientFixture.active() && privacyDeadline == 0 &&
                Files.isRegularFile(control.resolve("privacy-request-ready"))) {
            if (owner == null || !COMPLETED.contains(owner))
                throw new IllegalStateException("Privacy request preceded the prepared Alpha grid");
            var alpha = server.getPlayerList().getPlayer(owner);
            if (alpha == null) throw new IllegalStateException("Privacy Alpha disconnected before fixture registration");
            if (!(alpha.level().getBlockEntity(POS) instanceof MonitorEntity monitor) ||
                    monitor.node.getGrid() == null)
                throw new IllegalStateException("Privacy Alpha lost the prepared Monitor grid");
            var incident = IssueService.history(monitor.node.getGrid()).snapshot().stream()
                    .filter(entry -> entry.active() && entry.fault().output().equals("minecraft:diamond"))
                    .findFirst().orElseThrow(() -> new IllegalStateException("Real diamond incident is absent"));
            var target = com.ctux.split.core.internal.CoreMonitorDiagnostics.locate(alpha, incident.id());
            if (target == null || !target.output().equals("minecraft:diamond") ||
                    !target.positions().contains(POS.east(2)))
                throw new IllegalStateException("Privacy target is not the controlled diamond provider");
            MonitorConcurrentRecipientFixture.start(server, alpha, target);
            if (staleMenu == null ||
                    ((net.minecraft.world.inventory.AbstractContainerMenu) staleMenu).clickMenuButton(alpha, 0) ||
                    com.ctux.split.core.internal.CoreMonitorDiagnostics.locate(alpha,
                            UUID.fromString("e68fb04c-02d0-43ad-8b46-8f836c4f82d6")) != null)
                throw new IllegalStateException("Denied or stale Monitor request emitted a highlight");
            MonitorConcurrentRecipientFixture.assertDeniedQuiet();
            privacyDeadline = ticks + 200;
            Files.writeString(control.resolve("privacy-fixture-ready"), owner.toString());
        }
        if (MonitorConcurrentRecipientFixture.active()) {
            if (MonitorConcurrentRecipientFixture.realPackets() > 0) {
                MonitorConcurrentRecipientFixture.finish(Path.of(System.getProperty("ae2craftingtime.test.output")));
                Files.writeString(control.resolve("privacy-boundary-done"), owner.toString());
            } else if (ticks > privacyDeadline) {
                MonitorConcurrentRecipientFixture.finish(Path.of(System.getProperty("ae2craftingtime.test.output")));
                throw new IllegalStateException("Real Alpha Monitor highlight was not observed at Connection.send");
            }
        }
    }

    private static void runFresh(ServerPlayer player) throws Exception {
        if (stage == -1 || stage == 9) return;
        if (ticks > 2400) throw new IllegalStateException("Monitor fixture timed out at stage " + stage);
        var level = (ServerLevel) player.level();
        if (stage == 0) {
            var crafted = MonitorDriverRecipe.verify(player, false);
            if (!player.getInventory().getItem(0).isEmpty())
                throw new IllegalStateException("Comparator craft inventory slot is occupied");
            player.getInventory().setItem(0, crafted);
            player.getInventory().setChanged();
            if (CASE.equals("guide")) {
                MonitorDriverRecipe.verify(player, true);
                if (!player.getInventory().getItem(1).isEmpty())
                    throw new IllegalStateException("Guide probe inventory slot is occupied");
                player.getInventory().setItem(1, MonitorDriverRecipe.guideBook(player));
                player.getInventory().setChanged();
            }
            for (var at : BlockPos.betweenClosed(POS.offset(-9, -2, -7), POS.offset(9, 6, 9)))
                level.setBlockAndUpdate(at, at.getY() == POS.getY() - 2 ?
                        Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            MonitorDriverNative.daylight(level);
            player.teleportTo(2.5, 71, 1.5);
            level.setBlockAndUpdate(POS,
                    net.minecraft.world.level.block.Block.byItem(crafted.getItem()).defaultBlockState());
            for (int offset : new int[] {-1, 1})
                PartHelper.setPart(level, POS.east(offset), null, player,
                        AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT));
            place(level, POS.west(2), "ae2:16k_crafting_storage");
            place(level, POS.east(2), "ae2:pattern_provider");
            level.setBlockAndUpdate(POS.east(2).south(), Blocks.CHEST.defaultBlockState());
            place(level, POS.south(), "ae2:drive");
            place(level, POS.below(), "ae2:creative_energy_cell");
            place(level, POS.offset(6, 0, 6), "ae2issuesmonitor:monitor");
            stage = 1;
            return;
        }
        if (!(level.getBlockEntity(POS) instanceof MonitorEntity monitor) ||
                monitor.node.getGrid() == null || !monitor.node.isActive()) return;
        var grid = monitor.node.getGrid();
        var history = IssueService.history(grid);
        var cpu = (CraftingBlockEntity) level.getBlockEntity(POS.west(2));
        if (stage == 1) {
            var drive = (DriveBlockEntity) level.getBlockEntity(POS.south());
            if (drive.getMainNode().getGrid() != grid) {
                appeng.api.networking.GridHelper.createConnection(monitor.node.getNode(), drive.getMainNode().getNode());
                return;
            }
            if (drive.getInternalInventory().getStackInSlot(0).isEmpty())
                drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
            if (drive.getCellInventory(0) == null) return;
            if (!cpu.isFormed()) {
                var calculator = new appeng.me.cluster.implementations.CraftingCPUCalculator(cpu);
                var at = POS.west(2);
                calculator.updateBlockEntities(calculator.createCluster(level, at, at), level, at, at);
            }
            var provider = (PatternProviderBlockEntity) level.getBlockEntity(POS.east(2));
            provider.getLogic().getPatternInv().setItemDirect(0, MonitorDriverNative.pattern(
                    new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1),
                    new GenericStack(AEItemKey.of(Items.DIAMOND), 1)));
            stage = 2;
            return;
        }
        if (stage == 2) {
            if (cpu.getCluster() == null || !cpu.getCluster().isActive() ||
                    !grid.getCraftingService().isCraftable(AEItemKey.of(Items.DIAMOND))) return;
            var storage = grid.getStorageService().getInventory();
            if (storage.insert(AEItemKey.of(Items.COBBLESTONE), 64,
                    Actionable.MODULATE, IActionSource.empty()) < 4)
                return;
            plan = grid.getCraftingService().beginCraftingCalculation(level,
                    () -> IActionSource.ofMachine(cpu), AEItemKey.of(Items.DIAMOND), 4,
                    CalculationStrategy.REPORT_MISSING_ITEMS);
            stage = 3;
            return;
        }
        if (stage == 3) {
            if (!plan.isDone()) return;
            var calculated = plan.get();
            if (calculated == null || !calculated.missingItems().keySet().isEmpty() ||
                    calculated.patternTimes().isEmpty())
                throw new IllegalStateException("AE2 did not calculate the real controlled job");
            level.setBlockAndUpdate(POS.east(2).south(), Blocks.AIR.defaultBlockState());
            var result = grid.getCraftingService().submitJob(calculated, null, cpu.getCluster(),
                    false, IActionSource.ofMachine(cpu));
            if (!result.successful()) throw new IllegalStateException("AE2 job rejected: " + result);
            stage = 4;
            return;
        }
        if (stage == 4) {
            realIncident = history.snapshot().stream().anyMatch(e -> e.active() &&
                    e.fault().output().equals("minecraft:diamond"));
            if (!realIncident) return;
            seed(history, level.getGameTime());
            stage = 5;
        }
        if (stage == 5) {
            if (history.page(IssueHistory.Filter.ALL, 0).total() != 100) return;
            var other = (MonitorEntity) level.getBlockEntity(POS.offset(6, 0, 6));
            if (other.node.getGrid() == null) return;
            if (!IssueService.history(other.node.getGrid()).snapshot().isEmpty())
                throw new IllegalStateException("Monitor history leaked to another AE2 grid");
            if (com.ctux.split.core.internal.CoreMonitorDiagnostics.page(player,
                    IssueHistory.Filter.ALL, 0).total() != 0)
                throw new IllegalStateException("Incident read succeeded without an authorized menu");
            place(level, POS.north(2), "ae2issuesmonitor:monitor");
            PartHelper.setPart(level, POS.north(), null, player,
                    AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT));
            stage = 6;
            return;
        }
        if (stage == 6) {
            if (!(level.getBlockEntity(POS.north(2)) instanceof MonitorEntity temporary) ||
                    !temporary.node.isActive() || temporary.node.getGrid() != grid) return;
            MonitorHost.open(player, POS.north(2));
            if (!(player.containerMenu instanceof MonitorMenu opened) ||
                    opened.authorizedGrid(player) != grid)
                throw new IllegalStateException("Monitor positive menu authorization failed");
            staleMenu = opened;
            player.teleportTo(2.5, 71, -10.5);
            if (staleMenu.authorizedGrid(player) != null ||
                    com.ctux.split.core.internal.CoreMonitorDiagnostics.page(player,
                            IssueHistory.Filter.ALL, 0).total() != 0)
                throw new IllegalStateException("Moved player retained Monitor authority");
            player.teleportTo(2.5, 71, 1.5);
            level.setBlockAndUpdate(POS.north(), Blocks.AIR.defaultBlockState());
            stage = 7;
            return;
        }
        if (stage == 7) {
            if (staleMenu.authorizedGrid(player) != null) return;
            if (com.ctux.split.core.internal.CoreMonitorDiagnostics.locate(player,
                    history.snapshot().get(0).id()) != null)
                throw new IllegalStateException("Detached grid retained incident locate authority");
            level.setBlockAndUpdate(POS.north(2), Blocks.AIR.defaultBlockState());
            stage = 8;
            return;
        }
        if (stage == 8) {
            if (staleMenu.authorizedGrid(player) != null)
                throw new IllegalStateException("Removed Monitor retained stale menu authority");
            if (!monitor.node.isActive() || monitor.node.getGrid() != grid) return;
            player.closeContainer();
            if (staleMenu.authorizedGrid(player) != null)
                throw new IllegalStateException("Closed Monitor menu retained authority");
            MonitorHost.open(player, POS);
            var receipt = base(player, monitor, history);
            receipt.addProperty("realCraftIncident", realIncident);
            receipt.addProperty("seededIncidents", 99);
            receipt.addProperty("comparatorRecipe", true);
            if (!player.getInventory().getItem(0).is(MonitorMod.item("ae2issuesmonitor:monitor")))
                throw new IllegalStateException("Crafted comparator Monitor item was lost");
            receipt.addProperty("craftedComparatorMonitor", true);
            receipt.addProperty("guideRecipe", CASE.equals("guide"));
            receipt.addProperty("movedPlayerDenied", true);
            receipt.addProperty("detachedGridDenied", true);
            receipt.addProperty("removedMonitorDenied", true);
            receipt.addProperty("staleMenuDenied", true);
            success(player, receipt);
            stage = 9;
        }
    }

    private static void inspectExisting(ServerPlayer player, boolean beta) throws Exception {
        var level = (ServerLevel) player.level();
        if (!(level.getBlockEntity(POS) instanceof MonitorEntity monitor) ||
                !monitor.node.isActive() || monitor.node.getGrid() == null) return;
        if (beta) player.teleportTo(2.5, 71, 1.5);
        var history = IssueService.history(monitor.node.getGrid());
        if (history.snapshot().isEmpty()) throw new IllegalStateException("Existing Monitor grid lost its incidents");
        boolean item = player.getInventory().getItem(0).is(MonitorMod.item("ae2issuesmonitor:monitor"));
        if (CASE.startsWith("migration") && !item)
            throw new IllegalStateException("Historical Monitor inventory item lost");
        if (CASE.startsWith("migration") && history.snapshot().size() != 100)
            throw new IllegalStateException("Historical incident count changed");
        if (CASE.startsWith("migration")) {
            var guide = player.getInventory().getItem(1);
            var guideId = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(guide.getItem()).toString();
            if (guide.isEmpty() || !(guideId.equals("guideme:guide") ||
                    guideId.equals("minecraft:book")))
                throw new IllegalStateException("Historical guide stack lost");
        }
        if (CASE.equals("privacy") && !beta)
            throw new IllegalStateException("Privacy alpha did not prepare its own grid");
        MonitorHost.open(player, POS);
        var receipt = base(player, monitor, history);
        receipt.addProperty("historicalItem", item);
        receipt.addProperty("active", history.snapshot().stream().filter(IssueHistory.Entry::active).count());
        receipt.addProperty("resolved", history.snapshot().stream().filter(e -> !e.active()).count());
        receipt.addProperty("guideRecipe", CASE.startsWith("migration"));
        if (CASE.startsWith("migration")) {
            var idPath = level.getServer().getWorldPath(LevelResource.ROOT).resolve(".m1-active-id");
            var oldId = UUID.fromString(Files.readString(idPath).trim());
            boolean resolved = history.snapshot().stream().anyMatch(e -> e.id().equals(oldId) && !e.active());
            if (CASE.equals("migration-restart") && !resolved)
                throw new IllegalStateException("Original M1 active incident did not resolve after restart");
            receipt.addProperty("originalActiveResolved", resolved);
            var resolvedRows = history.page(IssueHistory.Filter.RESOLVED, 0).rows();
            int staleRow = -1;
            for (int index = 0; index < resolvedRows.size(); index++)
                if (!resolvedRows.get(index).detail().positions().isEmpty() &&
                        CoreMonitorDiagnostics.locate(player, resolvedRows.get(index).id()) == null) {
                    staleRow = index;
                    break;
                }
            if (staleRow < 0 || resolvedRows.get(staleRow).detail().positions().isEmpty())
                throw new IllegalStateException("No stale resolved provider is on the first Monitor page");
            receipt.addProperty("staleResolvedRow", staleRow);
            receipt.add("incidents", new com.google.gson.Gson().toJsonTree(history.snapshot()));
            receipt.addProperty("monitorItemCount", player.getInventory().getItem(0).getCount());
            receipt.addProperty("guideItemCount", player.getInventory().getItem(1).getCount());
            receipt.addProperty("historicalGuideItem", net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(player.getInventory().getItem(1).getItem()).toString());
        }
        success(player, receipt);
    }

    private static JsonObject base(ServerPlayer player, MonitorEntity monitor, IssueHistory history) {
        var receipt = new JsonObject();
        receipt.addProperty("case", CASE);
        receipt.addProperty("player", player.getUUID().toString());
        receipt.addProperty("monitorBlock", true);
        receipt.addProperty("gridActive", monitor.node.isActive());
        receipt.addProperty("incidentCount", history.snapshot().size());
        receipt.addProperty("pass", true);
        return receipt;
    }

    private static void success(ServerPlayer player, JsonObject receipt) throws Exception {
        write(receipt, "monitor-server-" + player.getUUID() + ".json");
        COMPLETED.add(player.getUUID());
        LOG.info("MONITOR_ENGINE SERVER_PASS case={} player={} incidents={}",
                CASE, player.getUUID(), receipt.get("incidentCount").getAsInt());
    }

    private static void writeFailure(String reason) {
        var receipt = new JsonObject();
        receipt.addProperty("case", CASE);
        receipt.addProperty("pass", false);
        receipt.addProperty("failure", reason);
        try { write(receipt, "monitor-server-failure.json"); }
        catch (Exception error) { LOG.error("Could not write Monitor failure receipt", error); }
    }

    private static void write(JsonObject receipt, String name) throws Exception {
        var output = Path.of(System.getProperty("ae2craftingtime.test.output"));
        Files.createDirectories(output);
        var temp = output.resolve(name + ".tmp");
        Files.writeString(temp, receipt.toString(), StandardCharsets.UTF_8);
        try (var channel = java.nio.channels.FileChannel.open(temp,
                java.nio.file.StandardOpenOption.WRITE)) { channel.force(true); }
        Files.move(temp, output.resolve(name), StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING);
    }

    private static void place(ServerLevel level, BlockPos pos, String id) {
        level.setBlockAndUpdate(pos,
                net.minecraft.world.level.block.Block.byItem(MonitorMod.item(id)).defaultBlockState());
    }

    private static void seed(IssueHistory history, long now) {
        var items = List.of("ae2:logic_processor", "ae2:printed_silicon", "ae2:fluix_crystal",
                "minecraft:gold_ingot", "ae2:calculation_processor", "ae2:engineering_processor",
                "minecraft:glass", "ae2:basic_card", "minecraft:redstone", "ae2:certus_quartz_crystal");
        for (int i = 98; i >= 0; i--) {
            var fault = new IssueHistory.Fault(items.get(i % 10),
                    com.ctux.monitor.MonitorMenu.REASONS[i % 8]);
            var hint = i == 2 ? POS.above(3) : POS.east(2);
            history.poll(MonitorDriverScenario.class, now - (i + 1) * 750L,
                    List.of(fault), key -> new IssueHistory.Detail(key.output(), "minecraft:overworld",
                            key.reason().equals("NO_PROVIDER") ? List.of() : List.of(hint.asLong())));
            history.finish(MonitorDriverScenario.class);
        }
    }
}
