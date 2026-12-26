package com.ctux.split.monitor.driver;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.contents.TranslatableContents;

/** One Forge driver retry for a timed-out first privacy login, before any world join. */
final class MonitorInitialReconnect {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ae2issuesmonitordriver");
    private static final String ADDRESS = System.getProperty("ae2craftingtime.test.dedicatedAddress", "");
    private static final String ROLE = System.getProperty("ae2craftingtime.test.role", "");
    private static final long DEADLINE = java.time.Duration.ofMinutes(2).toNanos();
    private static long startedAt;
    private static boolean joined;
    private static boolean retried;
    private static JoinMultiplayerScreen multiplayer;

    static void tick() {
        if (!"monitor-engine".equals(System.getProperty("ae2craftingtime.test.scenario", "")) ||
                !"privacy".equals(System.getProperty("ae2issuesmonitor.test.case", "")) ||
                !ADDRESS.matches("(127\\.0\\.0\\.1|localhost):[0-9]{1,5}") ||
                !(ROLE.equals("alpha") || ROLE.equals("beta"))) return;
        var minecraft = Minecraft.getInstance();
        if (!minecraft.getUser().getName().equals(ROLE.equals("alpha") ? "Ae2ctAlpha" : "Ae2ctBeta"))
            return;
        if (minecraft.level != null) { joined = true; return; }
        if (joined || startedAt != 0 && System.nanoTime() - startedAt > DEADLINE) return;
        if (startedAt == 0) startedAt = System.nanoTime();
        if (multiplayer != null) {
            if (minecraft.screen == multiplayer) {
                var server = new ServerData("AE2 Monitor privacy smoke", ADDRESS, false);
                var parent = multiplayer;
                multiplayer = null;
                ConnectScreen.startConnecting(parent, minecraft,
                        ServerAddress.parseString(ADDRESS), server, false);
            }
            return;
        }
        if (retried || minecraft.getConnection() != null ||
                !(minecraft.screen instanceof DisconnectedScreen disconnected)) return;
        var narration = disconnected.getNarrationMessage();
        if (narration.getSiblings().stream().noneMatch(component ->
                component.getContents() instanceof TranslatableContents translated &&
                        translated.getKey().equals("disconnect.timeout"))) return;
        retried = true;
        LOG.warn("MONITOR_ENGINE first loopback login interrupted: {}; retrying once", narration.getString());
        MonitorDriverClient.resetInitialDeadline();
        multiplayer = new JoinMultiplayerScreen(new TitleScreen());
        minecraft.setScreen(multiplayer);
    }

    private MonitorInitialReconnect() { }
}
