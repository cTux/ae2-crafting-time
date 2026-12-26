package com.ctux.ae2craftingtime.core;

import java.util.Objects;
import java.util.UUID;

/** Server-owned identity, independent of item counts and elapsed time. */
public record RowStatsJob(long cpuContext, UUID jobId) {
    public static final UUID NO_JOB = new UUID(0, 0);
    public static final UUID UNAVAILABLE_JOB = new UUID(-1, -1);

    public RowStatsJob {
        Objects.requireNonNull(jobId);
    }

    /** AE2 and supported addon CPUs expose the same crafting-link lifecycle. */
    public static UUID readJobId(Object cpu) {
        if (cpu == null) return NO_JOB;
        try {
            if (cpu.getClass().getName().equals("com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu"))
                return readTrinityJobId(cpu);
            var field = cpu.getClass().getName().equals("cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU")
                    ? "logic" : "craftingLogic";
            var logic = Objects.requireNonNull(IntegrationRead.field(cpu, field, Object.class));
            if (!Boolean.TRUE.equals(IntegrationRead.invoke(logic, "hasJob", Boolean.class))) return NO_JOB;
            var link = IntegrationRead.invoke(logic, "getLastLink", Object.class);
            return Objects.requireNonNull(IntegrationRead.invoke(link, "getCraftingID", UUID.class));
        } catch (IntegrationRead.Failure | NullPointerException unavailable) {
            // Fail closed if an addon no longer exposes its crafting link.
            return UNAVAILABLE_JOB;
        }
    }

    static UUID readTrinityJobId(Object cpu) {
        var logic = Objects.requireNonNull(IntegrationRead.field(cpu, "logic", Object.class));
        var job = IntegrationRead.field(logic, "job", Object.class);
        if (job == null) return NO_JOB;
        var link = Objects.requireNonNull(IntegrationRead.field(job, "link", Object.class));
        return Objects.requireNonNull(IntegrationRead.invoke(link, "getCraftingID", UUID.class));
    }

    public UUID forContext(long activeCpuContext) {
        return cpuContext == activeCpuContext ? jobId : NO_JOB;
    }
}
