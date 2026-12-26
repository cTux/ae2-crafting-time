package com.ctux.split.core.driver;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One delayed loopback join and at most one initial-login timeout retry for this driver client. */
@Mod.EventBusSubscriber(modid = "ae2craftingcoredriver", value = Dist.CLIENT)
public final class CoreDeferredConnect {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ae2craftingcoredriver");
    private static final String ADDRESS = System.getProperty("ae2craftingcore.test.deferredConnect", "");
    private static final long READY_NANOS = java.time.Duration.ofSeconds(10).toNanos();
    private static final long INITIAL_DEADLINE_NANOS = java.time.Duration.ofMinutes(2).toNanos();
    private static long readyAt;
    private static long firstAttemptAt;
    private static int phase;
    private static JoinMultiplayerScreen multiplayer;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || phase == 4 ||
                !ADDRESS.matches("(127\\.0\\.0\\.1|localhost):[0-9]{1,5}"))
            return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level != null) { phase = 4; return; }
        if (phase == 1 || phase == 3) {
            if (minecraft.screen != multiplayer) return;
            var server = new ServerData("AE2 Core dedicated smoke", ADDRESS, false);
            if (phase == 1) firstAttemptAt = System.nanoTime();
            phase = phase == 1 ? 2 : 4;
            ConnectScreen.startConnecting(multiplayer, minecraft, ServerAddress.parseString(ADDRESS), server, false);
            return;
        }
        if (phase == 2) {
            if (System.nanoTime() - firstAttemptAt > INITIAL_DEADLINE_NANOS) { phase = 4; return; }
            if (!(minecraft.screen instanceof DisconnectedScreen disconnected) ||
                    minecraft.getConnection() != null) return;
            var narration = disconnected.getNarrationMessage();
            if (narration.getSiblings().stream().noneMatch(component ->
                    component.getContents() instanceof TranslatableContents translated
                            && translated.getKey().equals("disconnect.timeout"))) { phase = 4; return; }
            LOG.warn("CORE_DRIVER first loopback login interrupted: {}; retrying once", narration.getString());
            multiplayer = new JoinMultiplayerScreen(new TitleScreen());
            phase = 3;
            minecraft.setScreen(multiplayer);
            return;
        }
        if (minecraft.getOverlay() != null || !(minecraft.screen instanceof TitleScreen parent)) {
            readyAt = 0;
            return;
        }
        if (readyAt == 0) { readyAt = System.nanoTime(); return; }
        if (System.nanoTime() - readyAt < READY_NANOS) return;
        multiplayer = new JoinMultiplayerScreen(parent);
        phase = 1;
        minecraft.setScreen(multiplayer);
    }

    private CoreDeferredConnect() { }
}
