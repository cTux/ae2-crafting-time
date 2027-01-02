package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ctux.ae2craftingtime.mc1201.ProfilerBridge;
import com.ctux.ae2craftingtime.testdriver.mixin.ProfilerBridgeObservationMixin;
import java.lang.invoke.MethodType;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.injection.Inject;

class ProfilerBridgeObservationTest {
    @Test
    void everyRequiredObserverHasANativeBridgeTarget() {
        var targets = new HashSet<String>();
        for (var method : ProfilerBridge.class.getDeclaredMethods()) {
            targets.add(method.getName());
            targets.add(
                    method.getName()
                            + MethodType.methodType(
                                            method.getReturnType(), method.getParameterTypes())
                                    .descriptorString());
        }
        var checked = new HashSet<String>();
        for (var handler : ProfilerBridgeObservationMixin.class.getDeclaredMethods()) {
            var inject = handler.getAnnotation(Inject.class);
            if (inject == null || inject.require() == 0) continue;
            checked.add(handler.getName());
            assertTrue(
                    Arrays.stream(inject.method()).anyMatch(targets::contains), handler::getName);
        }
        assertTrue(checked.contains("accepted"));
    }
}
