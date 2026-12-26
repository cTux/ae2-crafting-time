package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SplitCapabilitiesTest {
    @Test
    void privateConstructorIsCovered() throws Exception {
        var constructor = SplitCapabilities.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertNotNull(constructor.newInstance());
    }

    @Test
    void onlyRegisteredFunctionalityIsVisible() {
        assertFalse(SplitCapabilities.has("ae2craftingtime"));
        SplitCapabilities.functional("ae2craftingtime");
        assertTrue(SplitCapabilities.has("ae2craftingtime"));
        assertFalse(SplitCapabilities.has("ae2issuesmonitor"));
        assertThrows(IllegalArgumentException.class, () -> SplitCapabilities.functional("not-a-module"));
    }
}
