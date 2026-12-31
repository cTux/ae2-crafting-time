package com.ctux.ae2craftingtime.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ctux.ae2craftingtime.core.IntegrationCatalog;
import com.ctux.ae2craftingtime.core.IntegrationContract;
import com.ctux.ae2craftingtime.core.IntegrationSelection;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

class IntegrationBoundaryTest {
    @Test
    void jobCompletionReleasesOnlyUntrackedOutputsAndKeepsPlatformCleanup() throws Exception {
        var bridge = new ClassNode();
        try (var input =
                getClass()
                        .getResourceAsStream(
                                "/com/ctux/ae2craftingtime/mc1201/ProfilerBridge.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(bridge, 0);
        }
        var calls = new java.util.ArrayList<String>();
        var config = new HashSet<String>();
        var cleanup = new HashSet<String>();
        var unload = new HashSet<String>();
        var tick = new HashSet<String>();
        var shutdown = new HashSet<String>();
        for (var method : bridge.methods) {
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call)) continue;
                if (method.name.equals("configure")) config.add(call.name);
                if (method.name.equals("releaseScope")) cleanup.add(call.name);
                if (method.name.equals("releaseRemovedCpus")) unload.add(call.name);
                if (method.name.equals("flushCompletedSamples")) tick.add(call.name);
                if (method.name.equals("endServer")) shutdown.add(call.owner + "#" + call.name);
                if (method.name.equals("finishJob")
                        || method.name.startsWith("lambda$finishJob$")) {
                    calls.add(call.name);
                }
            }
        }
        assertTrue(
                calls.containsAll(
                        List.of(
                                "scopedKeys",
                                "clearPending",
                                "hasActiveOutput",
                                "releaseScope",
                                "removeStarts",
                                "removeRecordsForKeys",
                                "endJob")));
        assertTrue(cleanup.containsAll(List.of("clearWarnings", "clearScope", "finish", "clear")));
        assertTrue(tick.contains("releaseRemovedCpus"));
        assertTrue(
                unload.containsAll(
                        List.of(
                                "isRemoved",
                                "isCoreBlock",
                                "getCluster",
                                "detach",
                                "releaseScope",
                                "endJob")));
        assertFalse(unload.contains("finishJob"));
        assertTrue(shutdown.contains("com/ctux/ae2craftingtime/mc1201/IssueService#clear"));
        assertTrue(calls.indexOf("scopedKeys") < calls.indexOf("clearPending"));
        assertTrue(calls.indexOf("clearPending") < calls.indexOf("removeStarts"));
        boolean externalJobs = !IntegrationPlatform.TARGET.equals("26.1.2-neoforge");
        assertEquals(externalJobs, config.contains("externalJobScopes"));
        assertEquals(externalJobs, config.contains("clearDisabledScopes"));
        assertEquals(!externalJobs, config.contains("removeJobEstimates"));
    }

    @Test
    void contractInspectionRetainsOverloadsStaticFlagsAndPerCallerMultiplicity() {
        var node = new ClassNode();
        node.superName = "example/Parent";
        node.visitField(Opcodes.ACC_PRIVATE, "logic", "Lexample/Logic;", null, null);
        var first = node.visitMethod(Opcodes.ACC_STATIC, "run", "()V", null, null);
        first.visitInsn(Opcodes.NOP);
        first.visitMethodInsn(Opcodes.INVOKESTATIC, "example/Worker", "dispatch", "()V", false);
        first.visitMethodInsn(Opcodes.INVOKESTATIC, "example/Worker", "dispatch", "()V", false);
        var second = node.visitMethod(Opcodes.ACC_PUBLIC, "run", "(I)V", null, null);
        second.visitMethodInsn(Opcodes.INVOKESTATIC, "example/Worker", "dispatch", "()V", false);

        var members = IntegrationBytecode.describe(node).members();
        assertEquals(List.of("Lexample/Logic;"), members.get("field:logic"));
        assertEquals(List.of("()V", "(I)V"), members.get("method:run"));
        assertEquals(List.of("()V"), members.get("static:method:run"));
        assertEquals(List.of("2"), members.get("call:run()V->example/Worker#dispatch()V"));
        assertEquals(List.of("1"), members.get("call:run(I)V->example/Worker#dispatch()V"));
    }

    @Test
    void addonProfilingUsesWorldClockAtEveryEventAndRestoreSeam() throws Exception {
        var config =
                JsonParser.parseReader(
                                new InputStreamReader(
                                        getClass()
                                                .getResourceAsStream(
                                                        IntegrationPlatform.TARGET.equals(
                                                                        "1.20.1-fabric")
                                                                ? "/ae2craftingcore.mixins.json"
                                                                : "/ae2craftingcore-integrations.mixins.json"),
                                        StandardCharsets.UTF_8))
                        .getAsJsonObject();
        var mixins = config.getAsJsonArray("mixins");
        for (var adapter :
                List.of("ECOCraftingCpuLogicMixin", "Ae2LtTimeWheelCraftingCpuLogicMixin")) {
            var node = new ClassNode();
            try (var input =
                    getClass()
                            .getResourceAsStream(
                                    "/com/ctux/ae2craftingtime/mc1201/mixin/"
                                            + adapter
                                            + ".class")) {
                if ("JAVA_25".equals(config.get("compatibilityLevel").getAsString())) {
                    assertFalse(
                            mixins.contains(new com.google.gson.JsonPrimitive(adapter)), adapter);
                    assertNull(input, adapter);
                    continue;
                }
                // Fabric compiles the shared adapter for tests but does not register it.
                assertEquals(
                        !IntegrationPlatform.TARGET.equals("1.20.1-fabric"),
                        mixins.contains(new com.google.gson.JsonPrimitive(adapter)),
                        adapter);
                assertNotNull(input, adapter);
                new ClassReader(input).accept(node, 0);
            }
            assertFalse(
                    node.methods.stream()
                            .flatMap(
                                    method ->
                                            java.util.stream.StreamSupport.stream(
                                                    method.instructions.spliterator(), false))
                            .filter(MethodInsnNode.class::isInstance)
                            .map(MethodInsnNode.class::cast)
                            .anyMatch(
                                    call -> call.owner.equals("appeng/hooks/ticking/TickHandler")),
                    adapter);
            var restore =
                    adapter.startsWith("ECO")
                            ? "ae2craftingtime$restoredGrid"
                            : "ae2craftingtime$restoredJob";
            for (var method : List.of("ae2craftingtime$startJobAccuracy", restore)) {
                assertTrue(calls(node, method, "bind"), adapter + ":" + method);
            }
            for (var method :
                    List.of(
                            "ae2craftingtime$startJobAccuracy",
                            adapter.startsWith("ECO")
                                    ? "ae2craftingtime$dispatched"
                                    : "ae2craftingtime$profileExpectedOutput",
                            "ae2craftingtime$profileCompletedOutput",
                            adapter.startsWith("ECO")
                                    ? "ae2craftingtime$finishCapacity"
                                    : "ae2craftingtime$trackParallelCapacity")) {
                assertTrue(calls(node, method, "now"), adapter + ":" + method);
            }
            assertTrue(
                    calls(
                            node,
                            adapter.startsWith("ECO")
                                    ? "ae2craftingtime$finishTrackedJob"
                                    : "ae2craftingtime$finishJob",
                            "now"),
                    adapter + ":finish");
            assertTrue(
                    calls(
                            node,
                            adapter.startsWith("ECO")
                                    ? "ae2craftingtime$finishTrackedJob"
                                    : "ae2craftingtime$finishJob",
                            "discardJobWithoutClock"),
                    adapter + ":detached finish");
        }
    }

    private static boolean calls(ClassNode node, String methodName, String callName) {
        return node.methods.stream()
                .filter(method -> method.name.equals(methodName))
                .flatMap(
                        method ->
                                java.util.stream.StreamSupport.stream(
                                        method.instructions.spliterator(), false))
                .filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast)
                .anyMatch(call -> call.name.equals(callName));
    }

    @Test
    void trinityCandidateMatchesPinnedShippedBytecodeIncludingCalls() {
        if (!IntegrationPlatform.TARGET.equals("1.21.1-neoforge")) return;
        var candidate =
                IntegrationCatalog.CANDIDATES.stream()
                        .filter(value -> value.variant().equals("trinity-3-3-5"))
                        .findFirst()
                        .orElseThrow();
        var cache = new HashMap<String, IntegrationContract.ClassInfo>();
        var loader = getClass().getClassLoader();
        var contract =
                IntegrationContract.check(
                        candidate.contract(),
                        owner ->
                                cache.computeIfAbsent(
                                        owner,
                                        name ->
                                                IntegrationMixinPlugin.read(
                                                        name,
                                                        resource ->
                                                                loader.getResourceAsStream(
                                                                        resource))));
        assertNull(contract, contract);
        var logic =
                "com/fish_dan_/data_energistics/common/crafting/trinity/execution/cpu/TrinityDataCoreCpuLogic";
        var node = cache.get(logic);
        assertNotNull(node);
        var call =
                node.members().entrySet().stream()
                        .filter(entry -> entry.getKey().startsWith("call:insert"))
                        .filter(
                                entry ->
                                        entry.getKey().contains("TrinityExactKeyInventory#extract"))
                        .map(Map.Entry::getValue)
                        .toList();
        assertTrue(call.contains(List.of("3")));
        assertEquals(List.of("()V"), node.members().get("method:abortFailedSubmission"));
        var withoutAbort = new HashMap<>(cache);
        var withoutAbortMembers = new HashMap<>(node.members());
        withoutAbortMembers.remove("method:abortFailedSubmission");
        withoutAbort.put(
                logic, new IntegrationContract.ClassInfo(node.superName(), withoutAbortMembers));
        assertEquals(
                "missing:" + logic + "#method:abortFailedSubmission",
                IntegrationContract.check(candidate.contract(), withoutAbort::get));
        var altered = new HashMap<>(cache);
        var members = new HashMap<>(node.members());
        members.entrySet().removeIf(entry -> entry.getKey().startsWith("call:insert"));
        altered.put(logic, new IntegrationContract.ClassInfo(node.superName(), members));
        assertNotNull(IntegrationContract.check(candidate.contract(), altered::get));
    }

    @Test
    void trinitySyntheticCallbackMustRemainStatic() throws Exception {
        if (!IntegrationPlatform.TARGET.equals("1.21.1-neoforge")) return;
        var candidate =
                IntegrationCatalog.CANDIDATES.stream()
                        .filter(value -> value.variant().equals("trinity-3-3-5"))
                        .findFirst()
                        .orElseThrow();
        var logic =
                "com/fish_dan_/data_energistics/common/crafting/trinity/execution/cpu/TrinityDataCoreCpuLogic";
        var node = new ClassNode();
        try (var input = getClass().getClassLoader().getResourceAsStream(logic + ".class")) {
            assertNotNull(input);
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        var callback =
                node.methods.stream()
                        .filter(method -> method.name.equals("lambda$dispatchExactBatch$29"))
                        .findFirst()
                        .orElseThrow();
        assertTrue((callback.access & Opcodes.ACC_STATIC) != 0);
        callback.access &= ~Opcodes.ACC_STATIC;
        var changed = IntegrationBytecode.describe(node);
        assertFalse(changed.members().containsKey("static:method:lambda$dispatchExactBatch$29"));
        var cache = new HashMap<String, IntegrationContract.ClassInfo>();
        var loader = getClass().getClassLoader();
        assertNotNull(
                IntegrationContract.check(
                        candidate.contract(),
                        owner ->
                                owner.equals(logic)
                                        ? changed
                                        : cache.computeIfAbsent(
                                                owner,
                                                name ->
                                                        IntegrationMixinPlugin.read(
                                                                name,
                                                                resource ->
                                                                        loader.getResourceAsStream(
                                                                                resource)))));
    }

    @Test
    void startupAndAcceptedConfigWireRecoveryLifecycleSynchronously() throws Exception {
        var bridge = new ClassNode();
        try (var input =
                getClass()
                        .getResourceAsStream(
                                "/com/ctux/ae2craftingtime/mc1201/ProfilerBridge.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(bridge, 0);
        }
        for (var required : List.of("beginServer:begin", "load:ready", "endServer:stop")) {
            var parts = required.split(":");
            var method =
                    bridge.methods.stream()
                            .filter(value -> value.name.equals(parts[0]))
                            .findFirst()
                            .orElseThrow();
            assertTrue(
                    java.util.stream.StreamSupport.stream(method.instructions.spliterator(), false)
                            .filter(MethodInsnNode.class::isInstance)
                            .map(MethodInsnNode.class::cast)
                            .anyMatch(
                                    call ->
                                            call.owner.endsWith("CraftingJobRecovery$Lifecycle")
                                                    && call.name.equals(parts[1])),
                    required);
        }
        var options = new ClassNode();
        try (var input =
                getClass()
                        .getResourceAsStream(
                                "/com/ctux/ae2craftingtime/mc1201/ServerOptionsRuntime.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(options, 0);
        }
        var accept =
                options.methods.stream()
                        .filter(method -> method.name.equals("accept"))
                        .findFirst()
                        .orElseThrow();
        var calls =
                java.util.stream.StreamSupport.stream(accept.instructions.spliterator(), false)
                        .filter(MethodInsnNode.class::isInstance)
                        .map(MethodInsnNode.class::cast)
                        .toList();
        var disabled =
                java.util.stream.IntStream.range(0, calls.size())
                        .filter(
                                index ->
                                        calls.get(index).owner.endsWith("ProfilerBridge")
                                                && calls.get(index).name.equals("disabled"))
                        .findFirst()
                        .orElseThrow();
        var configured =
                java.util.stream.IntStream.range(0, calls.size())
                        .filter(
                                index ->
                                        calls.get(index).owner.endsWith("ProfilerBridge")
                                                && calls.get(index).name.equals("configure"))
                        .findFirst()
                        .orElseThrow();
        assertTrue(
                disabled < configured,
                "disable must invalidate pending recovery before config becomes active");
    }

    @Test
    void cpuSelectionListRetainsTheSharedRenderAndInputSeams() throws Exception {
        var node = new ClassNode();
        try (var input =
                getClass()
                        .getResourceAsStream("/appeng/client/gui/widgets/CPUSelectionList.class")) {
            assertNotNull(input);
            new ClassReader(input).accept(node, 0);
        }
        assertTrue(
                node.fields.stream()
                        .anyMatch(
                                field ->
                                        field.name.equals("buttonBg")
                                                && field.desc.equals(
                                                        "Lappeng/client/gui/style/Blitter;")));
        assertTrue(
                node.fields.stream()
                        .anyMatch(
                                field ->
                                        field.name.equals("bounds")
                                                && field.desc.equals(
                                                        "Lnet/minecraft/client/renderer/Rect2i;")));

        var draw =
                node.methods.stream()
                        .filter(method -> method.name.equals("drawBackgroundLayer"))
                        .findFirst()
                        .orElseThrow();
        var subList =
                java.util.stream.StreamSupport.stream(draw.instructions.spliterator(), false)
                        .filter(MethodInsnNode.class::isInstance)
                        .map(MethodInsnNode.class::cast)
                        .filter(
                                instruction ->
                                        instruction.owner.equals("java/util/List")
                                                && instruction.name.equals("subList")
                                                && instruction.desc.equals("(II)Ljava/util/List;"))
                        .findFirst()
                        .orElseThrow();
        var store = nextInstruction(subList);
        assertInstanceOf(VarInsnNode.class, store);
        assertEquals(Opcodes.ASTORE, store.getOpcode());
        var listLocals =
                draw.localVariables.stream()
                        .filter(local -> local.desc.equals("Ljava/util/List;"))
                        .toList();
        assertEquals(
                1, listLocals.size(), "ModifyVariable ordinal 0 must identify the post-slice list");
        assertEquals(((VarInsnNode) store).var, listLocals.get(0).index);

        assertTrue(
                node.methods.stream()
                        .anyMatch(
                                method ->
                                        method.name.equals("hitTestCpu")
                                                && method.desc.equals(
                                                        "(Lappeng/client/Point;)"
                                                                + "Lappeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuListEntry;")));
    }

    @Test
    void asmReadsAnOverlappingContractWithoutDefiningAnyClasses() {
        var classes = new HashMap<String, IntegrationContract.ClassInfo>();
        var owner = "cn/dancingsnow/neoecoae/api/me/ECOCraftingCPULogic";
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, "unused", "I", null, null).visitEnd();
        writer.visitMethod(Opcodes.ACC_PUBLIC, "getCraftingJobId", "()Ljava/util/UUID;", null, null)
                .visitEnd();
        writer.visitMethod(
                        Opcodes.ACC_PRIVATE,
                        "recordPushedPattern",
                        "(L" + owner + "$PendingPatternAccounting;)V",
                        null,
                        null)
                .visitEnd();
        writer.visitMethod(
                        Opcodes.ACC_PRIVATE,
                        "recordPushedPattern",
                        "(Lcn/dancingsnow/neoecoae/api/me/ExecutingCraftingJob;"
                                + "Lcn/dancingsnow/neoecoae/impl/crafting/fastpath/ECOExtractedPatternExecution;JZ)V",
                        null,
                        null)
                .visitEnd();
        writer.visitEnd();
        classes.put(
                owner,
                IntegrationMixinPlugin.read(
                        owner,
                        resource -> {
                            assertEquals(owner + ".class", resource);
                            return new java.io.ByteArrayInputStream(writer.toByteArray());
                        }));
        var selector =
                new IntegrationSelection(
                        IntegrationCatalog.CANDIDATES,
                        "1.20.1-forge",
                        true,
                        id -> "overlap-fixture",
                        c -> IntegrationContract.check(c.contract(), classes::get),
                        d -> {});
        assertTrue(selector.shouldApply("ECOCraftingCpuLogicMixin"));
        assertTrue(selector.shouldApply("NeoEcoLongBatchDispatchMixin"));
        assertFalse(selector.shouldApply("NeoEcoPendingDispatchMixin"));
        assertEquals(List.of("I"), classes.get(owner).members().get("field:unused"));
        assertNull(IntegrationMixinPlugin.read("absent", resource -> null));
        assertThrows(
                RuntimeException.class,
                () ->
                        IntegrationMixinPlugin.read(
                                "malformed",
                                resource ->
                                        new java.io.ByteArrayInputStream(new byte[] {1, 2, 3})));
        var failure = new java.io.IOException("fixture read failure");
        var thrown =
                assertThrows(
                        java.io.UncheckedIOException.class,
                        () ->
                                IntegrationMixinPlugin.read(
                                        "unreadable",
                                        resource ->
                                                new java.io.InputStream() {
                                                    @Override
                                                    public int read() throws java.io.IOException {
                                                        throw failure;
                                                    }
                                                }));
        assertSame(failure, thrown.getCause());
        assertEquals("batched-long", selector.snapshot().get("neoecoae").variant());
        assertTrue(
                IntegrationMixinPlugin.select(
                        selector, "example.NeoEcoLongBatchDispatchMixin", owner));
        var broken =
                new IntegrationSelection(
                        IntegrationCatalog.CANDIDATES,
                        "1.20.1-forge",
                        true,
                        id -> {
                            throw new IllegalStateException("unavailable metadata");
                        },
                        c -> null,
                        d -> {});
        var fatal =
                assertThrows(
                        org.spongepowered.asm.launch.MixinInitialisationError.class,
                        () ->
                                IntegrationMixinPlugin.select(
                                        broken, "example.NeoEcoLongBatchDispatchMixin", owner));
        assertEquals("unavailable metadata", fatal.getCause().getMessage());
        assertTrue(broken.snapshot().isEmpty());
    }

    @Test
    void everyConfigUsesTheSharedSelectorAndOwnsAllOptionalHooks() throws Exception {
        var neoEcoConfig = "ae2craftingtime-neoeco-status-split.mixins.json";
        var files =
                new java.util.ArrayList<>(
                        List.of(
                                "ae2craftingcore.mixins.json",
                                "ae2craftingtime-split.mixins.json"));
        if (!IntegrationPlatform.TARGET.equals("1.20.1-fabric"))
            files.add("ae2craftingcore-integrations.mixins.json");
        if (IntegrationPlatform.TARGET.equals("1.20.1-forge")) files.add(neoEcoConfig);
        var clientHooks =
                Set.of(
                        "NeoEcoStatusGridMixin",
                        "NeoEcoStatusCardMixin",
                        "LightningPlanScreenMixin",
                        "LightningPlanTableMixin");
        var packages = new HashMap<String, String>();
        var clients = new HashSet<String>();
        for (var file : files) {
            try (var input = getClass().getResourceAsStream("/" + file)) {
                assertNotNull(input, file);
                var json =
                        JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                                .getAsJsonObject();
                var mixinPackage = json.get("package").getAsString();
                boolean core = file.startsWith("ae2craftingcore");
                boolean required = file.equals("ae2craftingcore.mixins.json");
                boolean noSelector =
                        required
                                && Set.of("1.20.1-fabric", "26.1.2-neoforge")
                                        .contains(IntegrationPlatform.TARGET);
                assertEquals(!noSelector, json.has("plugin"), file);
                if (!noSelector) {
                    var pluginName = json.get("plugin").getAsString();
                    boolean forgeSuspension =
                            required && IntegrationPlatform.TARGET.equals("1.20.1-forge");
                    assertEquals(
                            forgeSuspension
                                    ? "com.ctux.ae2craftingtime.integration.ForgeSuspensionPlugin"
                                    : core
                                            ? CoreIntegrationMixinPlugin.class.getName()
                                            : file.equals(neoEcoConfig)
                                                    ? "com.ctux.ae2craftingtime.integration.NeoEcoStatusMixinPlugin"
                                                    : IntegrationMixinPlugin.class.getName(),
                            pluginName);
                    // Core initializes against the loader's live mod list, absent in a JVM test.
                    var type =
                            Class.forName(pluginName, false, getClass().getClassLoader())
                                    .asSubclass(
                                            org.spongepowered.asm.mixin.extensibility
                                                    .IMixinConfigPlugin.class);
                    if (forgeSuspension)
                        assertEquals(CoreIntegrationMixinPlugin.class, type.getSuperclass());
                    var constructor = type.getConstructor();
                    if (!core) {
                        var plugin = constructor.newInstance();
                        plugin.onLoad(mixinPackage);
                        assertNull(plugin.getRefMapperConfig());
                        assertNull(plugin.getMixins());
                        plugin.acceptTargets(Set.of(), Set.of());
                    }
                }
                assertEquals(required, json.get("required").getAsBoolean());
                assertEquals(
                        core ? 1 : 0,
                        json.getAsJsonObject("injectors").get("defaultRequire").getAsInt());
                json.getAsJsonArray("mixins")
                        .forEach(m -> assertNull(packages.put(m.getAsString(), mixinPackage)));
                if (json.has("client"))
                    json.getAsJsonArray("client")
                            .forEach(
                                    m -> {
                                        assertNull(packages.put(m.getAsString(), mixinPackage));
                                        clients.add(m.getAsString());
                                    });
            }
        }
        var all = packages.keySet();
        assertTrue(
                all.contains("CraftingStatusMenuAccessor"),
                "production status accessor must be packaged");
        assertTrue(clients.contains("CPUSelectionListMixin"), "CPU list renderer must be packaged");
        assertFalse(
                clients.contains("CrazyAe2CpuListRenderMixin"),
                "CPU list compatibility must stay in the proven core mixin config");
        assertFalse(
                clients.contains("CrazyAe2CpuListCompatibilityMixin"),
                "CPU list compatibility must not target addon-private handlers");
        var shipped = new java.util.ArrayList<>(IntegrationCatalog.CANDIDATES);
        shipped.addAll(com.ctux.ae2craftingtime.core.CoreIntegrationCatalog.CANDIDATES);
        for (var candidate : shipped) {
            if (candidate.targets().contains(IntegrationPlatform.TARGET)) {
                assertTrue(all.containsAll(candidate.mixins()), candidate.variant());
                for (var mixin : candidate.mixins()) {
                    assertEquals(
                            candidate.clientOnly() || clientHooks.contains(mixin),
                            clients.contains(mixin),
                            mixin);
                }
            }
        }
        for (var mixin : all) {
            var node = new ClassNode();
            var path = "/" + packages.get(mixin).replace('.', '/') + "/" + mixin + ".class";
            try (var input = getClass().getResourceAsStream(path)) {
                assertNotNull(input, mixin);
                new ClassReader(input).accept(node, ClassReader.SKIP_CODE);
            }
            boolean pseudo =
                    node.invisibleAnnotations != null
                            && node.invisibleAnnotations.stream()
                                    .anyMatch(
                                            a ->
                                                    a.desc.equals(
                                                            "Lorg/spongepowered/asm/mixin/Pseudo;"));
            if (pseudo && mixin.equals("AdvancedCpuRestore26Mixin")) {
                // Restore has its own ABI check in addition to the AdvancedAE candidate.
                assertEquals("26.1.2-neoforge", IntegrationPlatform.TARGET);
                assertTrue(all.contains("AdvancedCraftingCpuLogicMixin"));
                var selector = new ClassNode();
                try (var input =
                        CoreIntegrationMixinPlugin.class.getResourceAsStream(
                                "CoreIntegrationMixinPlugin.class")) {
                    new ClassReader(input).accept(selector, 0);
                }
                assertTrue(calls(selector, "shouldApplyMixin", "selectAdvancedRestore26"));
            } else if (pseudo
                    && Set.of(
                                    "AdvancedCraftingSuspensionLogicMixin",
                                    "NeoEcoCraftingSuspensionLogicMixin",
                                    "LightningCraftingSuspensionLogicMixin")
                            .contains(mixin)) {
                assertEquals("1.20.1-forge", IntegrationPlatform.TARGET);
                var selector = new ClassNode();
                try (var input =
                        CoreIntegrationMixinPlugin.class.getResourceAsStream(
                                "ForgeSuspensionPlugin.class")) {
                    new ClassReader(input).accept(selector, 0);
                }
                assertTrue(calls(selector, "shouldApplyMixin", "applies"));
            } else if (pseudo) {
                assertTrue(shipped.stream().anyMatch(c -> c.mixins().contains(mixin)), mixin);
            }
            if (mixin.equals("CPUSelectionListOrderMixin")) {
                var slice =
                        node.methods.stream()
                                .filter(
                                        method ->
                                                method.name.equals("ae2craftingtime$sliceTtcFrame"))
                                .findFirst()
                                .orElseThrow();
                var modify =
                        slice.visibleAnnotations.stream()
                                .filter(a -> a.desc.endsWith("/ModifyVariable;"))
                                .findFirst()
                                .orElseThrow();
                assertEquals(List.of("drawBackgroundLayer"), annotationValue(modify, "method"));
                assertEquals(0, annotationValue(modify, "ordinal"));
                assertEquals(0, annotationValue(modify, "require"));
                var store = (org.objectweb.asm.tree.AnnotationNode) annotationValue(modify, "at");
                assertEquals("STORE", annotationValue(store, "value"));
                var hit =
                        node.methods.stream()
                                .filter(method -> method.name.equals("ae2craftingtime$hitTtcFrame"))
                                .findFirst()
                                .orElseThrow();
                var wrap =
                        hit.visibleAnnotations.stream()
                                .filter(a -> a.desc.endsWith("/WrapOperation;"))
                                .findFirst()
                                .orElseThrow();
                assertEquals(List.of("getTooltip", "onMouseUp"), annotationValue(wrap, "method"));
                assertEquals(0, annotationValue(wrap, "require"));
                var head =
                        (org.objectweb.asm.tree.AnnotationNode)
                                ((List<?>) annotationValue(wrap, "at")).get(0);
                assertEquals("INVOKE", annotationValue(head, "value"));
                assertEquals(
                        "Lappeng/client/gui/widgets/CPUSelectionList;hitTestCpu(Lappeng/client/Point;)"
                                + "Lappeng/menu/me/crafting/CraftingStatusMenu$CraftingCpuListEntry;",
                        annotationValue(head, "target"));
            }
        }
    }

    private static Object annotationValue(
            org.objectweb.asm.tree.AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) return annotation.values.get(i + 1);
        }
        return null;
    }

    private static AbstractInsnNode nextInstruction(AbstractInsnNode instruction) {
        var next = instruction.getNext();
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        return next;
    }
}
