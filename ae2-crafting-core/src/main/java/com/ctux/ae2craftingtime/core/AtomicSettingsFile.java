package com.ctux.ae2craftingtime.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class AtomicSettingsFile {
    @FunctionalInterface
    interface Writer {
        void write(Path temporary) throws IOException;
    }

    /** A bare filename resolves in its file system's working directory. A root is not a file. */
    static void replace(Path destination, Writer writer) throws IOException {
        var target = destination.toAbsolutePath();
        var parent = target.getParent();
        if (parent == null) {
            throw new IOException("Settings destination must name a file: " + destination);
        }
        Files.createDirectories(parent);
        var temporary = Files.createTempFile(parent, target.getFileName().toString(), ".tmp");
        try {
            writer.write(temporary);
            Files.move(
                    temporary,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private AtomicSettingsFile() {}
}
