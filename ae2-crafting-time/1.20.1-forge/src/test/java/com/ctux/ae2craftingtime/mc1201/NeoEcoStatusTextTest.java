package com.ctux.ae2craftingtime.mc1201;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.neoeco.NeoEcoStatusEntry;
import com.ctux.ae2craftingtime.neoeco.NeoEcoStatusText;
import java.math.BigInteger;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class NeoEcoStatusTextTest {
    @Test
    void estimateRequiresBothRowDataAndConnectionSupport() {
        var row = new Row();
        ClientOptionsRuntime.setConnectionSupportForTests(() -> true);
        try {
            assertNull(NeoEcoStatusText.estimate(row));
            var estimate = new TtcEstimate(12500, false);
            row.ae2craftingtime$estimate(estimate);
            var line = NeoEcoStatusText.estimate(row);
            assertNotNull(line);
            assertEquals(TtcComponents.estimate(estimate).getString(), line.getString());
            assertTrue(NeoEcoStatusText.isEstimate(line));
            assertFalse(NeoEcoStatusText.isEstimate(Component.literal(line.getString())));
            assertFalse(
                    NeoEcoStatusText.isEstimate(Component.translatable("gui.neoecoae.quantity")));
            ClientOptionsRuntime.setConnectionSupportForTests(() -> false);
            assertNull(NeoEcoStatusText.estimate(row));
        } finally {
            ClientOptionsRuntime.setConnectionSupportForTests(null);
        }
    }

    private static final class Row implements NeoEcoStatusEntry {
        private TtcEstimate estimate;

        @Override
        public AEKey key() {
            throw new AssertionError();
        }

        @Override
        public BigInteger active() {
            throw new AssertionError();
        }

        @Override
        public BigInteger pending() {
            throw new AssertionError();
        }

        @Override
        public TtcEstimate ae2craftingtime$estimate() {
            return estimate;
        }

        @Override
        public void ae2craftingtime$estimate(TtcEstimate value) {
            estimate = value;
        }
    }
}
