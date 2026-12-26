package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.RowStatsRequestId;
import com.ctux.ae2craftingtime.core.RowStatsRequests;
import com.ctux.ae2craftingtime.mc1201.net.StatsRequestC2S;
import net.minecraft.client.Minecraft;

public final class ClientStatsRequests {
    private static final RowStatsRequests REQUESTS = new RowStatsRequests();
    private static long nextRejectedDebugAt;
    private static Context debugSnapshotContext;
    private static RowStatsRequestId debugSnapshotId;

    public static void request(ProfileKey key) { request(key, true); }
    public static void requestBackground(ProfileKey key) { request(key, false); }

    private static void request(ProfileKey key, boolean visible) {
        if (prepare()) REQUESTS.request(key, visible, now());
    }

    public static void tick() {
        ClientOptionsRuntime.tick();
        if (!prepare()) return;
        var keys = REQUESTS.drain(now());
        if (!keys.isEmpty()) {
            StatsNetwork.sendToServer(new StatsRequestC2S(
                    keys.stream().map(ProfileKey::outputId).distinct().toList(),
                    REQUESTS.next(StatsRequestContext.cpuContext(Minecraft.getInstance().player.containerMenu))));
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT, () ->
                    com.ctux.ae2craftingtime.core.DebugEvent.of(
                            com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                            com.ctux.ae2craftingtime.core.DebugEvent.Module.TIME,
                            com.ctux.ae2craftingtime.core.DebugEvent.Kind.REQUEST_SENT,
                            null, "ae2craftingtime:rows",
                            com.ctux.ae2craftingtime.core.DebugEvent.Outcome.ACCEPTED));
        }
    }

    public static void receiveJob(com.ctux.ae2craftingtime.core.RowStatsJob job) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != (int) (job.cpuContext() >> 32)
                || !(player.containerMenu instanceof RowStatsJobMenu menu)) return;
        menu.ae2craftingtime$rowStatsJob(job);
        prepare();
    }

    public static boolean acceptSnapshot(RowStatsRequestId requestId, long responseCpuContext) {
        boolean accepted = prepare() && REQUESTS.accept(requestId,
                StatsRequestContext.cpuContext(Minecraft.getInstance().player.containerMenu), responseCpuContext);
        if (!accepted && com.ctux.ae2craftingtime.core.DebugHub.enabled(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT)) {
            long now = System.nanoTime();
            if (now >= nextRejectedDebugAt) {
                nextRejectedDebugAt = now + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
                com.ctux.ae2craftingtime.core.DebugHub.emit(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT, () ->
                        com.ctux.ae2craftingtime.core.DebugEvent.of(
                                com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                                com.ctux.ae2craftingtime.core.DebugEvent.Module.TIME,
                                com.ctux.ae2craftingtime.core.DebugEvent.Kind.SYNC_FAILED,
                                null, "ae2craftingtime:rows",
                                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.STALE));
            }
        }
        if (accepted && com.ctux.ae2craftingtime.core.DebugHub.enabled(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT)) {
            var minecraft = Minecraft.getInstance();
            debugSnapshotContext = new Context(minecraft.getConnection(), minecraft.screen,
                    minecraft.player.containerMenu);
            debugSnapshotId = requestId;
        }
        return accepted;
    }

    /** Diagnostics never reuse a response token after its screen, CPU or job changes. */
    public static String debugToken() {
        if (!com.ctux.ae2craftingtime.core.DebugHub.enabled(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT) || debugSnapshotContext == null)
            return null;
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen == null ||
                minecraft.getConnection() != debugSnapshotContext.connection() ||
                minecraft.screen != debugSnapshotContext.screen() ||
                minecraft.player.containerMenu != debugSnapshotContext.menu()) return null;
        var menu = minecraft.player.containerMenu;
        long context = StatsRequestContext.cpuContext(menu);
        var job = menu instanceof RowStatsJobMenu jobMenu
                ? jobMenu.ae2craftingtime$rowStatsJob().forContext(context)
                : com.ctux.ae2craftingtime.core.RowStatsJob.NO_JOB;
        return debugSnapshotId.matchesContext(context) && debugSnapshotId.matchesJob(job)
                ? com.ctux.ae2craftingtime.core.DebugHub.currentClientToken() : null;
    }

    private static boolean prepare() {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen == null || !StatsNetwork.canSend()) {
            clear();
            return false;
        }
        if (REQUESTS.prepare(new Context(minecraft.getConnection(), minecraft.screen, minecraft.player.containerMenu),
                StatsRequestContext.cpuContext(minecraft.player.containerMenu))) {
            ClientStats.clear();
        }
        var menu = minecraft.player.containerMenu;
        var jobId = menu instanceof RowStatsJobMenu jobMenu
                ? jobMenu.ae2craftingtime$rowStatsJob().forContext(StatsRequestContext.cpuContext(menu))
                : com.ctux.ae2craftingtime.core.RowStatsJob.NO_JOB;
        if (REQUESTS.observeJob(jobId)) ClientStats.clear();
        return true;
    }

    private static long now() { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()); }
    public static void clear() {
        REQUESTS.clear(); debugSnapshotContext = null; debugSnapshotId = null; nextRejectedDebugAt = 0;
    }
    private record Context(Object connection, Object screen, Object menu) { }
    private ClientStatsRequests() { }
}
