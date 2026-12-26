package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;

class TimeClientSettingsTest {
    @Test void everyOwnerValueRoundTripsWithoutChangingCoreBadge() {
        var original = new ClientConfig();
        original.features().setEnabled(OptionFeature.PLAN_ROWS, false);
        original.features().setEnabled(OptionFeature.BADGE_BACKGROUND, true);
        original.setBadgeOpacity(139);
        original.setPlanSort(1);
        original.setStatusSort(0);
        original.setColor(ClientConfig.Color.WAITING, 0x123456);
        var values = TimeClientSettings.write(original);
        assertEquals("139", values.get("ae2craftingcore:badgeOpacity"));
        assertEquals("false", values.get("ae2craftingtime:planRows"));
        var restored = TimeClientSettings.read(values);
        assertFalse(restored.features().enabled(OptionFeature.PLAN_ROWS));
        assertTrue(restored.features().enabled(OptionFeature.BADGE_BACKGROUND));
        assertEquals(139, restored.badgeOpacity());
        assertEquals(1, restored.planSort());
        assertEquals(0, restored.statusSort());
        assertEquals(0x123456, restored.color(ClientConfig.Color.WAITING));
    }

    @Test void absentTimeKeysKeepDefaultsAndInvalidInputIsRejected() {
        var values = new LinkedHashMap<>(CoreSettingsValues.client(new ClientConfig()));
        assertEquals(2, TimeClientSettings.read(values).planSort());
        values.put("ae2craftingtime:planSort", "4");
        assertThrows(IllegalArgumentException.class, () -> TimeClientSettings.read(values));
    }
}
