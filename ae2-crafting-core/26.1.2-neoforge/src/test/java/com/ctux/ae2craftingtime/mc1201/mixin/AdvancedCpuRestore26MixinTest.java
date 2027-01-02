package com.ctux.ae2craftingtime.mc1201.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.junit.jupiter.api.Test;

class AdvancedCpuRestore26MixinTest {
    private final AdvancedCpuRestore26Mixin adapter = new AdvancedCpuRestore26Mixin() {};

    @Test
    void readsEachWrittenCpuEntryWithoutSharingTheRootPayload() {
        var writer = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        var cpus = writer.childrenList("cpus");
        cpus.addChild().child("cpu").putString("marker", "first");
        cpus.addChild().child("cpu").putString("marker", "second");
        var root =
                TagValueInput.create(
                        ProblemReporter.DISCARDING, RegistryAccess.EMPTY, writer.buildResult());
        Operation<ValueInput.ValueInputList> lists =
                args -> ((ValueInput) args[0]).childrenListOrEmpty((String) args[1]);
        Operation<ValueInput> child = args -> ((ValueInput) args[0]).childOrEmpty((String) args[1]);

        var entries = adapter.ae2craftingcore$readWrittenCpuList(root, "cpuList", lists).iterator();
        assertEquals(
                "first",
                adapter.ae2craftingcore$readCurrentCpu(root, "cpu", child, entries.next())
                        .getStringOr("marker", ""));
        assertEquals(
                "second",
                adapter.ae2craftingcore$readCurrentCpu(root, "cpu", child, entries.next())
                        .getStringOr("marker", ""));
    }

    @Test
    void preservesAnExistingLegacyCpuList() {
        var writer = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        writer.childrenList("cpuList").addChild().child("cpu").putString("marker", "legacy");
        writer.childrenList("cpus").addChild().child("cpu").putString("marker", "new");
        var root =
                TagValueInput.create(
                        ProblemReporter.DISCARDING, RegistryAccess.EMPTY, writer.buildResult());
        Operation<ValueInput.ValueInputList> lists =
                args -> ((ValueInput) args[0]).childrenListOrEmpty((String) args[1]);
        var entry =
                adapter.ae2craftingcore$readWrittenCpuList(root, "cpuList", lists)
                        .iterator()
                        .next();
        assertEquals("legacy", entry.childOrEmpty("cpu").getStringOr("marker", ""));
    }
}
