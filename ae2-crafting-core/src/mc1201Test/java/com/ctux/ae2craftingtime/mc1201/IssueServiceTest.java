package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.IssueHistory;
import java.lang.reflect.Proxy;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IssueServiceTest {
    private static IGrid grid(IssueService service) {
        return (IGrid) Proxy.newProxyInstance(IGrid.class.getClassLoader(), new Class<?>[]{IGrid.class},
                (proxy, method, args) -> {
                    assertEquals("getService", method.getName());
                    assertEquals(IssueService.class, args[0]);
                    return service;
                });
    }

    @Test void topologyIdentityChangeClosesOldIncidentEvenWhenTheServiceSurvives() {
        var history = new IssueHistory();
        var scope = new Object();
        var fault = new IssueHistory.Fault("minecraft:glass", "NO_TARGET");
        IssueService.bindScope(scope, history, "overworld|16,80,16");
        history.poll(scope, 10, List.of(fault), f -> new IssueHistory.Detail("Glass", "minecraft:overworld", List.of()));
        var oldId = history.snapshot().get(0).id();
        IssueService.bindScope(scope, history, "");
        assertFalse(history.snapshot().get(0).active());
        history.poll(scope, 11, List.of(fault), f -> new IssueHistory.Detail("Glass", "minecraft:overworld", List.of()));
        assertTrue(history.snapshot().stream().anyMatch(entry -> entry.active() && !entry.id().equals(oldId)));
        IssueService.finish(scope);
        assertTrue(history.snapshot().stream().noneMatch(IssueHistory.Entry::active));
    }

    @Test void nodeBasedStorageWritesOneCopyAndRestoresItWithoutGridStorage() {
        var pivot = (appeng.api.networking.IGridNode) Proxy.newProxyInstance(IGrid.class.getClassLoader(),
                new Class<?>[]{appeng.api.networking.IGridNode.class}, (p, method, args) -> null);
        var owner = (IGrid) Proxy.newProxyInstance(IGrid.class.getClassLoader(), new Class<?>[]{IGrid.class},
                (p, method, args) -> pivot);
        var source = new IssueService(owner);
        var first = IssueService.history(grid(source));
        first.poll(this, 10, List.of(new IssueHistory.Fault("minecraft:glass", "NO_TARGET")),
                f -> new IssueHistory.Detail("Glass", "minecraft:overworld", List.of(5L)));
        var tag = new CompoundTag();
        source.saveNodeData(null, tag);
        assertFalse(tag.contains(IssueStorage.PREFIX + 0));
        source.saveNodeData(pivot, tag);
        assertTrue(tag.contains(IssueStorage.PREFIX + 0));
        var target = new IssueService(owner);
        target.addNode(pivot, tag);
        first.finish(this);
        assertEquals(first.snapshot(), IssueService.history(grid(target)).snapshot());
    }

    @Test void controllerlessTimingHistoryBelongsToOneGridEvenWhenThereAreNoIncidents() {
        var pivot = (appeng.api.networking.IGridNode) Proxy.newProxyInstance(IGrid.class.getClassLoader(),
                new Class<?>[]{appeng.api.networking.IGridNode.class}, (p, method, args) -> null);
        var services = new IssueService[1];
        var owner = (IGrid) Proxy.newProxyInstance(IGrid.class.getClassLoader(), new Class<?>[]{IGrid.class},
                (p, method, args) -> method.getName().equals("getPivot") ? pivot : services[0]);
        services[0] = new IssueService(owner);
        var first = IssueService.controllerlessId(owner);
        var tag = new CompoundTag();
        services[0].saveNodeData(pivot, tag);
        services[0] = new IssueService(owner);
        assertNotEquals(first, IssueService.controllerlessId(owner));
        services[0] = new IssueService(owner);
        services[0].addNode(pivot, tag);
        assertEquals(first, IssueService.controllerlessId(owner));
    }

    @Test void restoresOnlyValidEntriesIntoTheOwningGrid() {
        var source = new IssueService(null);
        var first = IssueService.history(grid(source));
        var target = new IssueService(null);
        var other = IssueService.history(grid(target));
        var tag = new CompoundTag();
        target.read(null);
        target.read(tag);
        for (int i = 0; i < 101; i++) {
            var fault = new IssueHistory.Fault("minecraft:glass", "NO_TARGET");
            first.poll(this, i, List.of(fault), f -> new IssueHistory.Detail("Glass", "minecraft:overworld", List.of(3L)));
            first.finish(this);
        }
        source.write(tag);
        assertTrue(other.snapshot().isEmpty());
        target.read(tag);
        target.read(tag);
        assertEquals(first.snapshot(), other.snapshot());
        assertEquals(100, other.snapshot().size());
        tag.putByteArray(IssueStorage.PREFIX + 0, new byte[32769]);
        tag.putByteArray(IssueStorage.PREFIX + 1, new byte[] {123});
        var partial = new IssueService(null);
        partial.read(tag);
        assertEquals(first.snapshot().subList(2, 100), IssueService.history(grid(partial)).snapshot());
    }
}
