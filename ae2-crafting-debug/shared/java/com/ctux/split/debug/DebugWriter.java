package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** One asynchronous writer for one logical side and world/client session. */
public final class DebugWriter implements AutoCloseable {
    @FunctionalInterface interface Gate { void await() throws InterruptedException; }
    @FunctionalInterface interface ChannelWriter { int write(FileChannel channel, ByteBuffer bytes) throws IOException; }
    private static final int QUEUE_LIMIT = 1024;
    private static final String FILE_PATTERN =
            "debug-[a-f0-9]{32}-(client|server)-[a-f0-9]{32}-[0-9]{4}\\.jsonl";
    private final Path directory;
    private final DebugLimits limits;
    private final DebugEvent.Side side;
    private final String process;
    private final String session;
    private final Consumer<String> warning;
    private final DebugHistory history = new DebugHistory();
    final CraftingTrail trail = new CraftingTrail(this::observe);
    private record Pending(DebugHistory.Entry entry, List<DebugHistory.Entry> actions) { }
    private final ArrayBlockingQueue<Pending> queue = new ArrayBlockingQueue<>(QUEUE_LIMIT);
    private final AtomicBoolean admitting = new AtomicBoolean(true);
    private final AtomicLong dropped = new AtomicLong();
    private final Thread worker;
    private final Gate beforeOpen;
    private final ChannelWriter channelWriter;
    private final int shutdownMillis;
    private FileChannel data;
    private FileChannel activeLockChannel;
    private FileLock activeLock;
    private Path activeFile;
    private long bytes;
    private long sequence;
    private int segment;
    private volatile boolean failed;
    private volatile boolean ready;

    public DebugWriter(Path directory, DebugLimits limits, DebugEvent.Side side,
            String process, Consumer<String> warning) throws IOException {
        this(directory, limits, side, process, warning, () -> { },
                (channel, bytes) -> channel.write(bytes), 2000);
    }

    DebugWriter(Path directory, DebugLimits limits, DebugEvent.Side side,
            String process, Consumer<String> warning, Gate beforeOpen,
            ChannelWriter channelWriter, int shutdownMillis) throws IOException {
        if (directory == null || limits == null || side == null || !DebugLogCodec.token(process) || warning == null)
            throw new IllegalArgumentException("invalid Debug writer construction");
        if (beforeOpen == null || channelWriter == null || shutdownMillis < 1)
            throw new IllegalArgumentException("invalid Debug writer operations");
        this.directory = directory.toAbsolutePath().normalize();
        this.limits = limits;
        this.side = side;
        this.process = process;
        this.session = UUID.randomUUID().toString().replace("-", "");
        this.warning = warning;
        this.beforeOpen = beforeOpen;
        this.channelWriter = channelWriter;
        this.shutdownMillis = shutdownMillis;
        worker = new Thread(this::run, "ae2craftingdebug-writer-" + side.name().toLowerCase(java.util.Locale.ROOT));
        worker.setDaemon(true);
        worker.start();
    }

    public String sessionToken() { return session; }
    public boolean ready() { return ready; }
    public boolean failed() { return failed; }
    public long dropped() { return dropped.get(); }
    String actions() { return DebugHistory.actions(history.snapshot(), System.nanoTime(), 8192); }

    private void observe(CraftingTrail.Step step) {
        submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.DEBUG, DebugEvent.Kind.CONTROL,
                null, step.item(), DebugEvent.Outcome.OBSERVED), step);
    }

    public boolean submit(DebugEvent event) {
        return submit(event, null);
    }

    private synchronized boolean submit(DebugEvent event, CraftingTrail.Step step) {
        if (event == null || event.side() != side || !admitting.get() || failed) return false;
        var entry = new DebugHistory.Entry(System.nanoTime(), event, step);
        var pending = new Pending(entry, DebugHistory.unexpected(event) ? history.snapshot() : null);
        history.remember(entry);
        if (queue.offer(pending)) return true;
        dropped.updateAndGet(value -> Math.min(1_000_000L, value + 1));
        return false;
    }

    private void run() {
        try {
            beforeOpen.await();
            for (Path ancestor = directory; ancestor != null; ancestor = ancestor.getParent())
                if (Files.isSymbolicLink(ancestor)) throw new IOException("Debug destination uses a link");
            Files.createDirectories(directory);
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Debug destination is unavailable");
            ready = true;
            while (admitting.get() || !queue.isEmpty()) {
                var pending = queue.poll(100, TimeUnit.MILLISECONDS);
                if (pending == null) continue;
                long lost = dropped.getAndSet(0);
                if (lost > 0) write(new DebugEvent(side, DebugEvent.Module.DEBUG,
                        DebugEvent.Kind.DROPPED, null, null, DebugEvent.Outcome.FAILED,
                        (int) Math.min(lost, 1_000_000L), null, java.util.List.of()));
                write(pending.entry(), pending.actions());
            }
            long lost = dropped.getAndSet(0);
            if (lost > 0) write(new DebugEvent(side, DebugEvent.Module.DEBUG,
                    DebugEvent.Kind.DROPPED, null, null, DebugEvent.Outcome.FAILED,
                    (int) Math.min(lost, 1_000_000L), null, java.util.List.of()));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            dropped.updateAndGet(value -> Math.min(1_000_000L, value + queue.size()));
            queue.clear();
        } catch (Exception error) {
            failed = true;
            dropped.updateAndGet(value -> Math.min(1_000_000L, value + queue.size()));
            queue.clear();
            warning.accept("Debug writer disabled: " + error.getClass().getSimpleName());
        } finally {
            try { if (ready) { closeSegment(); if (!failed) prune(); } }
            catch (Exception error) { warning.accept("Debug writer close failed: " + error.getClass().getSimpleName()); }
        }
    }

    private void write(DebugEvent event) throws IOException {
        write(new DebugHistory.Entry(System.nanoTime(), event, null), null);
    }

    private void write(DebugHistory.Entry event, List<DebugHistory.Entry> actions) throws IOException {
        String line;
        try { line = DebugLogCodec.encode(event, process, session, ++sequence, Instant.now(), actions); }
        catch (IllegalArgumentException oversize) {
            dropped.updateAndGet(value -> Math.min(1_000_000L, value + 1));
            return;
        }
        byte[] raw = line.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (raw.length > limits.maxFileBytes()) {
            dropped.updateAndGet(value -> Math.min(1_000_000L, value + 1));
            return;
        }
        if (data == null) openSegment();
        else if (bytes + raw.length > limits.maxFileBytes()) {
            closeSegment();
            openSegment();
            prune();
        }
        var buffer = ByteBuffer.wrap(raw);
        try {
            while (buffer.hasRemaining()) channelWriter.write(data, buffer);
        } catch (IOException partial) {
            try { data.truncate(bytes); } catch (IOException ignored) { partial.addSuppressed(ignored); }
            throw partial;
        }
        bytes += raw.length;
    }

    private void openSegment() throws IOException {
        if (segment > 9999) throw new IOException("Debug segment limit reached");
        String name = "debug-" + process + "-" + side.name().toLowerCase(java.util.Locale.ROOT) + "-" + session +
                "-" + String.format(java.util.Locale.ROOT, "%04d", segment++) + ".jsonl";
        var file = directory.resolve(name).normalize();
        if (!file.getParent().equals(directory)) throw new IOException("Debug file escaped directory");
        var lockFile = directory.resolve(name + ".lock");
        activeLockChannel = FileChannel.open(lockFile, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE);
        try {
            activeLock = activeLockChannel.tryLock();
            if (activeLock == null) throw new IOException("Debug session lock unavailable");
            var marker = ByteBuffer.wrap(ownerMarker(name).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            while (marker.hasRemaining()) activeLockChannel.write(marker);
            data = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            activeFile = file;
            bytes = 0;
        } catch (IOException | RuntimeException error) {
            try { closeSegment(); }
            catch (IOException cleanup) { error.addSuppressed(cleanup); }
            throw error;
        }
    }

    private void closeSegment() throws IOException {
        IOException failure = null;
        try { if (data != null) data.force(false); }
        catch (IOException error) { failure = error; }
        try { if (data != null) data.close(); }
        catch (IOException error) {
            if (failure == null) failure = error; else failure.addSuppressed(error);
        }
        try { if (activeLock != null) activeLock.release(); }
        catch (IOException error) {
            if (failure == null) failure = error; else failure.addSuppressed(error);
        }
        try { if (activeLockChannel != null) activeLockChannel.close(); }
        catch (IOException error) {
            if (failure == null) failure = error; else failure.addSuppressed(error);
        }
        data = null;
        activeLock = null;
        activeLockChannel = null;
        activeFile = null;
        if (failure != null) throw failure;
    }

    /** Aggregate retention uses a directory lock plus each segment's active lock. */
    private void prune() throws IOException {
        var guard = directory.resolve(".retention.lock");
        if (Files.isSymbolicLink(guard) || (Files.exists(guard, LinkOption.NOFOLLOW_LINKS) &&
                !Files.isRegularFile(guard, LinkOption.NOFOLLOW_LINKS)))
            throw new IOException("Debug retention guard is not a regular file");
        try (var channel = FileChannel.open(guard, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            FileLock directoryLock;
            try { directoryLock = channel.tryLock(); }
            catch (OverlappingFileLockException busy) { return; }
            if (directoryLock == null) return;
            try (directoryLock) {
                var closed = new ArrayList<Path>();
                try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.jsonl")) {
                    for (var file : files) {
                        if (!file.getFileName().toString().matches(FILE_PATTERN) ||
                                !file.toAbsolutePath().normalize().getParent().equals(directory) ||
                                !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                        var sidecar = directory.resolve(file.getFileName() + ".lock");
                        if (!Files.isRegularFile(sidecar, LinkOption.NOFOLLOW_LINKS)) continue;
                        try {
                            if (Files.size(sidecar) > 160 || !Files.readString(sidecar,
                                    java.nio.charset.StandardCharsets.US_ASCII).equals(
                                            ownerMarker(file.getFileName().toString()))) continue;
                        } catch (IOException unreadableForeign) { continue; }
                        try (var handle = FileChannel.open(sidecar, StandardOpenOption.WRITE)) {
                            FileLock segmentLock;
                            try { segmentLock = handle.tryLock(); }
                            catch (OverlappingFileLockException active) { continue; }
                            if (segmentLock == null) continue;
                            segmentLock.release();
                            closed.add(file);
                        }
                    }
                }
                closed.sort(Comparator.comparing((Path file) -> {
                    try { return Files.getLastModifiedTime(file, LinkOption.NOFOLLOW_LINKS).toMillis(); }
                    catch (IOException error) { return Long.MAX_VALUE; }
                }).thenComparing(file -> file.getFileName().toString()));
                for (int i = 0; i < closed.size() - limits.retainedFiles(); i++) {
                    var file = closed.get(i);
                    Files.delete(file);
                    Files.deleteIfExists(directory.resolve(file.getFileName() + ".lock"));
                }
            }
        }
    }

    private static String ownerMarker(String filename) { return "AE2CT-DEBUG/1:" + filename + "\n"; }

    @Override public void close() {
        if (!admitting.getAndSet(false)) return;
        try {
            worker.join(shutdownMillis);
            if (worker.isAlive()) {
                long pending = queue.size();
                worker.interrupt();
                worker.join(500);
                warning.accept("Debug writer shutdown discarded up to " +
                        Math.min(1_000_000L, pending + dropped.get()) + " records");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            worker.interrupt();
        }
        if (worker.isAlive()) warning.accept("Debug writer shutdown deadline exceeded");
    }
}
