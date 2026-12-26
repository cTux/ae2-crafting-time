package com.ctux.split.guide.driver;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Runs on the dedicated server thread; client evidence is recorded separately. */
public final class GuideDriverScenario {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingguidedriver");
    private static final String PHASE = System.getProperty("ae2craftingtime.test.guidePhase", "");
    private static final boolean ACTIVE = "guide-engine".equals(
            System.getProperty("ae2craftingtime.test.scenario", ""));
    private static boolean complete;
    private static int ticks;

    private GuideDriverScenario() { }

    public static void tick(MinecraftServer server) {
        if (!ACTIVE || complete || ++ticks % 5 != 0) return;
        if (!System.getProperty("ae2craftingtime.test.world", "").equals("ae2-crafting-time"))
            throw new IllegalStateException("Guide driver requires the marked disposable world");
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        if (players.size() != 1) throw new IllegalStateException("Guide case requires one client");
        var player = players.get(0);
        var output = Path.of(System.getProperty("ae2craftingtime.test.output"));
        var receipt = new JsonObject();
        receipt.addProperty("phase", PHASE);
        receipt.addProperty("guidePresent", GuideDriverModState.loaded("ae2craftingguide"));
        receipt.addProperty("timePresent", GuideDriverModState.loaded("ae2craftingtime"));
        receipt.addProperty("safeToSave", false);
        boolean disposableWorldVerified = false;
        try {
            var worldPath = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            var markerPath = worldPath.resolve(".ae2-crafting-guide-fixture.json");
            var expectedId = System.getProperty("ae2craftingtime.test.guideWorldId", "");
            if (!Files.isRegularFile(markerPath) || !expectedId.matches("[a-f0-9]{32}") ||
                    !worldPath.getFileName().toString()
                            .equals("ae2-crafting-time"))
                throw new IllegalStateException("Guide disposable world identity is missing");
            var marker = JsonParser.parseString(Files.readString(markerPath)).getAsJsonObject();
            if (!"ae2-crafting-guide".equals(marker.get("sourceFixtureId").getAsString()) ||
                    !expectedId.equals(marker.get("disposableWorldId").getAsString()))
                throw new IllegalStateException("Guide disposable world identity does not match");
            disposableWorldVerified = true;
            receipt.addProperty("disposableWorldId", expectedId);
            if (!java.util.Set.of("import", "restart", "removed", "removed-restart",
                    "reinstall", "reinstall-restart", "time").contains(PHASE))
                throw new IllegalStateException("Unknown guide phase " + PHASE);
            var importPhase = PHASE.equals("import");
            var guideExpected = !PHASE.startsWith("removed");
            if (GuideDriverModState.loaded("ae2craftingguide") != guideExpected)
                throw new IllegalStateException("Phase disagrees with installed Guide");
            boolean timeExpected = PHASE.equals("time") || PHASE.startsWith("removed");
            if (timeExpected != GuideDriverModState.loaded("ae2craftingtime"))
                throw new IllegalStateException("Phase disagrees with installed Time");
            var bookPath = Path.of(System.getProperty("ae2craftingtime.test.guideBook"));
            if (!Files.isRegularFile(bookPath)) throw new IllegalStateException("M1 source stack missing");
            var stack = importPhase ?
                    GuideDriverStack.read(bookPath, player) :
                    player.getInventory().getItem(1);
            if (stack.isEmpty()) throw new IllegalStateException("Saved guide stack did not resolve");
            String item = GuideDriverStack.itemId(stack);
            if (!item.equals("minecraft:book") && !item.equals("guideme:guide"))
                throw new IllegalStateException("Saved guide item resolved as " + item);
            if (stack.getCount() != 1) throw new IllegalStateException("Guide count changed");
            String serialized = GuideDriverStack.serialize(stack, player);
            if (!serialized.contains("ae2craftingtime:guide"))
                throw new IllegalStateException("Guide identity marker or component missing");
            if (!GuideDriverStack.matchesSource(bookPath, stack, player))
                throw new IllegalStateException("Saved guide differs structurally from the exact M1 stack");
            receipt.addProperty("bookItemId", item);
            receipt.addProperty("count", stack.getCount());
            receipt.addProperty("identity", "ae2craftingtime:guide");
            receipt.addProperty("serializedStack", serialized);
            receipt.addProperty("serializedStackSha256", sha(serialized));
            receipt.addProperty("sourceStructurallyEqual", true);
            receipt.addProperty("inputSha256", HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(bookPath))));
            if (guideExpected) {
                var crafted = GuideDriverRecipe.craft(player);
                if (crafted.isEmpty() || !GuideDriverStack.itemId(crafted).equals(item) ||
                        !GuideDriverStack.serialize(crafted, player).contains("ae2craftingtime:guide"))
                    throw new IllegalStateException("Real guide recipe changed its result identity");
                receipt.addProperty("recipeCrafted", true);
                receipt.addProperty("recipeItemId", GuideDriverStack.itemId(crafted));
            } else {
                receipt.addProperty("recipeCrafted", false);
            }
            if (importPhase) {
                if (!player.getInventory().getItem(1).isEmpty())
                    throw new IllegalStateException("Import slot is occupied; refusing overwrite");
                if (GuideDriverModState.fabric() && !player.getInventory().getItem(2).isEmpty())
                    throw new IllegalStateException("Ordinary book control slot is occupied");
                player.getInventory().setItem(1, stack);
                if (GuideDriverModState.fabric())
                    player.getInventory().setItem(2, new ItemStack(Items.BOOK));
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
            }
            if (GuideDriverModState.fabric()) {
                var ordinary = player.getInventory().getItem(2);
                if (!GuideDriverStack.itemId(ordinary).equals("minecraft:book") ||
                        GuideDriverStack.serialize(ordinary, player).contains("ae2craftingtime:guide"))
                    throw new IllegalStateException("Ordinary Fabric book control is not unmarked");
                receipt.addProperty("ordinaryBookControl", true);
            }
            receipt.addProperty("safeToSave", true);
            receipt.addProperty("pass", true);
            complete = true;
            LOG.info("GUIDE_ENGINE SERVER_PASS phase={} item={} sha256={}",
                    PHASE, item, receipt.get("serializedStackSha256").getAsString());
        } catch (Exception error) {
            receipt.addProperty("pass", false);
            receipt.addProperty("failure", error.toString());
            complete = true;
            LOG.error("GUIDE_ENGINE SERVER_FAIL phase={}; do not save this world", PHASE, error);
        }
        try {
            Files.createDirectories(output);
            var staging = output.resolve("guide-result.json.tmp");
            Files.writeString(staging, receipt.toString(), StandardCharsets.UTF_8);
            try (var channel = FileChannel.open(staging, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            Files.move(staging, output.resolve("guide-result.json"),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception error) {
            if (disposableWorldVerified) Runtime.getRuntime().halt(72);
            throw new IllegalStateException("Could not write Guide server receipt", error);
        }
        if (!receipt.get("pass").getAsBoolean() && disposableWorldVerified)
            Runtime.getRuntime().halt(73);
    }

    private static String sha(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                text.getBytes(StandardCharsets.UTF_8)));
    }
}
