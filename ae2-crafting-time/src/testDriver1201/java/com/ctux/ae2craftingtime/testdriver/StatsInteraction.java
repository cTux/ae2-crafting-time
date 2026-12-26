package com.ctux.ae2craftingtime.testdriver;

import com.ctux.ae2craftingtime.testdriver.mixin.ChatComponentAccessor;
import net.minecraft.client.Minecraft;

/** Sends the same real modifier clicks used by the plan, status, and Tree screens. */
final class StatsInteraction {
    // The server limits chat actions per player, across all UI scenarios in a suite.
    private static long nextGlobalStatsClick;
    private boolean keyboardUsed;
    private int clickPhase;
    private boolean clicked;
    private int chatCount;
    private long nextStatsClick;
    private long clickedAt;
    private long clickedAmount;
    private net.minecraft.network.chat.Component received;

    net.minecraft.network.chat.Component received() { return received; }

    void next() { clicked = false; received = null; }

    boolean click(Minecraft minecraft, UiSnapshot snapshot, String output, boolean reset) {
        return click(minecraft, snapshot, output, reset, true, 1);
    }

    boolean click(Minecraft minecraft, UiSnapshot snapshot, String output, boolean reset, long amount) {
        return click(minecraft, snapshot, output, reset, true, amount);
    }

    boolean clickWithoutStats(Minecraft minecraft, UiSnapshot snapshot, String output, boolean reset) {
        return click(minecraft, snapshot, output, reset, false, 1);
    }

    private boolean click(Minecraft minecraft, UiSnapshot snapshot, String output, boolean reset, boolean expectResponse,
            long amount) {
        var chat = ((ChatComponentAccessor) minecraft.gui.getChat()).ae2craftingtime_test_driver$messages();
        if (!clicked) {
            if (System.nanoTime() < Math.max(nextStatsClick, nextGlobalStatsClick)) return false;
            if (!DriverPlatform.focus(minecraft)) {
                releaseKeys();
                clickPhase = 0;
                return false;
            }
            if (clickPhase++ == 0) {
                chatCount = chat.size();
                key(0x11, false);
                if (reset) key(0x12, false);
                return false;
            }
            if (!DriverPlatform.modifiers(minecraft, reset)) return false;
            var row = snapshot.rows().stream().filter(r -> r.outputId().equals(output)).findFirst().orElseThrow();
            clickedAmount = amount;
            DriverPlatform.click(minecraft, row.cell().centerX(), row.cell().centerY());
            releaseKeys();
            clicked = true;
            clickedAt = System.nanoTime();
            nextGlobalStatsClick = Math.max(nextGlobalStatsClick, clickedAt
                    + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(
                            com.ctux.ae2craftingtime.core.PlayerMessageRateLimit.COOLDOWN_MILLIS + 250));
            clickPhase = 0;
        }
        String expected = reset ? "Cleared TTC stats for " + output : output + " x" + clickedAmount + ":";
        long matches = chat.size() > chatCount ? chat.subList(0, chat.size() - chatCount).stream()
                .filter(message -> message.content().getString().contains(expected)).count() : 0;
        if (matches > 1) throw new IllegalStateException("Duplicated stats response: " + expected);
        if (!expectResponse) {
            if (matches != 0) throw new IllegalStateException("Disabled read boundary sent stats action: " + expected);
            return System.nanoTime() - clickedAt > java.util.concurrent.TimeUnit.SECONDS.toNanos(1);
        }
        boolean received = matches == 1;
        if (received) this.received = chat.subList(0, chat.size() - chatCount).stream()
                .map(message -> message.content()).filter(message -> message.getString().contains(expected))
                .findFirst().orElseThrow();
        if (received) {
            nextStatsClick = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(
                    com.ctux.ae2craftingtime.core.PlayerMessageRateLimit.COOLDOWN_MILLIS);
            nextGlobalStatsClick = Math.max(nextGlobalStatsClick, nextStatsClick);
        }
        return received;
    }

    void releaseKeys() {
        if (keyboardUsed) {
            key(0x12, true);
            key(0x11, true);
            keyboardUsed = false;
        }
    }

    private void key(int code, boolean release) {
        // Send native XWayland modifiers only to the isolated Ubuntu desktop.
        if (!"Codex-Weaselway".equals(System.getenv("WSL_DISTRO_NAME"))
                || System.getenv("HYPRLAND_INSTANCE_SIGNATURE") == null
                || !"wayland-1".equals(System.getenv("WAYLAND_DISPLAY"))) {
            throw new IllegalStateException("Private Ubuntu desktop required for modifier input");
        }
        try {
            var command = new ProcessBuilder("/usr/local/bin/qa", "run", "xdotool",
                    release ? "keyup" : "keydown", code == 0x11 ? "Control_L" : "Alt_L").start();
            if (!command.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
                command.destroyForcibly();
                throw new IllegalStateException("Modifier input timed out");
            }
            if (command.exitValue() != 0) throw new IllegalStateException("Native modifier input was rejected");
            keyboardUsed = true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Modifier input interrupted", interrupted);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Could not send private modifier input", failure);
        }
    }
}
