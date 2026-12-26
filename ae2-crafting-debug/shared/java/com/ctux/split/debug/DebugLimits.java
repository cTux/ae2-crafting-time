package com.ctux.split.debug;

/** Values are read once when a logical-side logging session starts. */
public record DebugLimits(int maxFileKiB, int retainedFiles) {
    public static final DebugLimits DEFAULT = new DebugLimits(8192, 4);
    public DebugLimits {
        if (maxFileKiB < 4 || maxFileKiB > 65536 || retainedFiles < 1 || retainedFiles > 20)
            throw new IllegalArgumentException("Debug log limits are outside supported ranges");
    }
    public long maxFileBytes() { return maxFileKiB * 1024L; }
}
