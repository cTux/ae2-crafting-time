package com.ctux.ae2craftingtime.mc1201;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.core.StallDiagnostic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class TtcComponentsTest {
    @Test
    void ellipsisUsesStyledCodepointWidthsAndKeepsTheFullSource() {
        var splitter = new net.minecraft.client.StringSplitter((codepoint, style) -> style.isBold() ? 2f : 1f);
        var text = Component.literal("A").withStyle(ChatFormatting.RED)
                .append(Component.literal("😀BC").withStyle(ChatFormatting.BOLD))
                .append(Component.literal(" tail").withStyle(ChatFormatting.GREEN));
        assertEquals(text, TtcComponents.fitWithEllipsis(text, splitter, 12));
        assertEquals(text, TtcComponents.fitWithEllipsis(text, splitter, 13));
        var fitted = TtcComponents.fitWithEllipsis(text, splitter, 6);
        assertEquals("A😀...", fitted.getString());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), fitted.getSiblings().get(0).getStyle().getColor());
        assertTrue(fitted.getSiblings().get(1).getStyle().isBold());
        assertEquals("A😀BC tail", text.getString());
        assertEquals("...", TtcComponents.fitWithEllipsis(text, splitter, 3).getString());
        assertEquals("", TtcComponents.fitWithEllipsis(text, splitter, 2).getString());
        assertEquals("", TtcComponents.fitWithEllipsis(Component.empty(), splitter, 0).getString());
    }

    @Test
    void nonReadyTotalKeepsNumericTimeAndNormalColor() {
        ClientOptionsRuntime.setConnectionSupportForTests(() -> true);
        try {
            var fast = new com.ctux.ae2craftingtime.core.TtcEstimate(5, true);
            var numeric = TtcText.totalTtc(fast, false);
            var large = TtcText.totalTtc(new com.ctux.ae2craftingtime.core.TtcEstimate(Long.MAX_VALUE, false));
            assertTrue(((Component) ((TranslatableContents) large.getContents()).getArgs()[0])
                    .getString().endsWith("~2.56e12h?"));
            assertTrue(((Component) ((TranslatableContents) numeric.getContents()).getArgs()[0])
                    .getString().endsWith("5ms"));
            assertEquals(ClientOptionsRuntime.current().color(com.ctux.ae2craftingtime.core.ClientConfig.Color.TOTAL),
                    numeric.getStyle().getColor().getValue());
        } finally { ClientOptionsRuntime.setConnectionSupportForTests(null); }
    }
    @Test
    void instantIsGreenAndConfidenceWinsForEachClient() {
        var low = new com.ctux.ae2craftingtime.core.TtcEstimate(1, false);
        assertEquals("5ms?", TtcComponents.estimate(low, true, false).getString());
        var fast = new com.ctux.ae2craftingtime.core.TtcEstimate(5, true);
        assertEquals("🥇 text.ae2craftingtime.instant", TtcComponents.estimate(fast, true, true).getString());
        assertEquals(0x55FF55, TtcComponents.estimate(fast, true, false).getStyle().getColor().getValue());
        assertEquals("5ms", TtcComponents.estimate(fast, false, false).getString());
        assertEquals("6ms", TtcComponents.estimate(new com.ctux.ae2craftingtime.core.TtcEstimate(5.01, true),
                true, false).getString());
    }
    @Test
    void craftingRowSymbolsUseTextColorWithoutChangingTheSource() {
        var source = TtcComponents.decorate(Component.translatable("text.ae2craftingtime.no_power")
                .withStyle(ChatFormatting.RED), true);
        var row = TtcComponents.rowSymbolsInTextColor(source, 0x404040);
        assertEquals(source.getString(), row.getString());
        assertEquals(0xFF5555, row.getSiblings().get(0).getStyle().getColor().getValue());
        assertEquals(0xFF5555, source.getSiblings().get(0).getStyle().getColor().getValue());
        var estimate = Component.empty().append(Component.literal("⌚ ").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("~1s"));
        assertEquals(0x404040, TtcComponents.rowSymbolsInTextColor(estimate, 0x404040)
                .getSiblings().get(0).getStyle().getColor().getValue());
        var plain = Component.literal("plain").withStyle(ChatFormatting.GREEN);
        assertEquals(plain.getString(), TtcComponents.rowSymbolsInTextColor(plain, 0x404040).getString());
        assertEquals(0x55FF55, TtcComponents.rowSymbolsInTextColor(plain, 0x404040)
                .getSiblings().get(0).getStyle().getColor().getValue());
    }

    @Test
    void localSettingsAndNestedChatKeepOriginalUntouched() {
        var raw = Component.translatable("chat.type.text", Component.literal("player"),
                Component.translatable("text.ae2craftingtime.chat.delayed",
                        Component.literal("output"),
                        Component.translatable("text.ae2craftingtime.chat.delayed.word")
                                .withStyle(ChatFormatting.RED),
                        Component.translatable("text.ae2craftingtime.value.whole_seconds", 4), "~8s"));
        var off = TtcComponents.decorate(raw, false);
        var on = TtcComponents.decorate(raw, true);
        assertEquals(raw, off);
        assertEquals("chat.type.text", TtcComponents.translation(on).getKey());
        var nested = (Component) ((TranslatableContents) on.getContents()).getArgs()[1];
        var args = ((TranslatableContents) nested.getContents()).getArgs();
        assertEquals("⚠ ", ((Component) args[1]).getSiblings().get(0).getString());
        var seconds = (Component) ((TranslatableContents) ((Component) args[2]).getContents()).getArgs()[0];
        assertEquals("⌚ ", seconds.getSiblings().get(0).getString());
        assertEquals("⌚ ", ((Component) args[3]).getSiblings().get(0).getString());
        assertEquals(raw.getString(), off.getString());
        assertEquals(on, TtcComponents.decorate(on, true));
    }

    @Test
    void headingsHaveIndependentColorAndKnownTranslation() {
        var status = TtcComponents.decorate(Component.translatable("text.ae2craftingtime.no_power"), true);
        assertEquals("⚡ ", status.getSiblings().get(0).getString());
        assertEquals("text.ae2craftingtime.no_power", TtcComponents.translation(status).getKey());
        assertEquals(0xFF5555, status.getSiblings().get(0).getStyle().getColor().getValue());
        var unknown = Component.translatable("text.ae2craftingtime.unknown_key");
        assertEquals("text.ae2craftingtime.unknown_key",
                TtcComponents.translation(TtcComponents.decorate(unknown, true)).getKey());
        assertTrue(TtcComponents.decorate(Component.literal("other chat"), true).getSiblings().isEmpty());
        for (var word : new String[] {"no_power", "no_space"}) {
            var blocked = TtcComponents.decorate(Component.translatable("text.ae2craftingtime.chat.blocked",
                    Component.literal("output"),
                    Component.translatable("text.ae2craftingtime.chat." + word + ".word"),
                    Component.literal("details")), true);
            var reason = (Component) ((TranslatableContents) blocked.getContents()).getArgs()[1];
            assertEquals(word.equals("no_power") ? "⚡ " : "⚠ ", reason.getSiblings().get(0).getString());
        }
    }

    @Test
    void actualProviderLinksDecorateShowTextWithoutChangingClickOrSource() {
        var raw = DelayedChatText.delayedMessage("output", UUID.randomUUID(), 40, 100);
        var copy = TtcComponents.decorate(raw, true);
        var rawName = (Component) ((TranslatableContents) raw.getContents()).getArgs()[0];
        var name = (Component) ((TranslatableContents) copy.getContents()).getArgs()[0];
        assertEquals(rawName.getStyle().getClickEvent(), name.getStyle().getClickEvent());
        assertEquals("→ ", TtcHover.showText(name.getStyle()).getSiblings().get(0).getString());
        assertEquals("text.ae2craftingtime.chat.delayed.hint",
                TtcComponents.translation(TtcHover.showText(name.getStyle())).getKey());
        assertEquals("text.ae2craftingtime.chat.delayed.hint",
                TtcComponents.translation(TtcHover.showText(rawName.getStyle())).getKey());
        assertNull(TtcHover.showText(TtcComponents.decorate(Component.literal("plain"), true).getStyle()));

        var highlight = DelayedChatText.highlightingMessage(Component.literal("provider"),
                List.of(new BlockPos(1, 2, 3)), "overworld");
        var decorated = TtcComponents.decorate(highlight, true);
        var rawCoords = (Component) ((TranslatableContents) highlight.getContents()).getArgs()[1];
        var coords = (Component) ((TranslatableContents) TtcComponents.translation(decorated)).getArgs()[1];
        var rawLink = rawCoords.getSiblings().get(0);
        var link = coords.getSiblings().get(0);
        assertEquals(rawLink.getStyle().getClickEvent(), link.getStyle().getClickEvent());
        assertEquals("→ ", TtcHover.showText(link.getStyle()).getSiblings().get(0).getString());
        assertEquals("text.ae2craftingtime.chat.teleport.hint",
                TtcComponents.translation(TtcHover.showText(link.getStyle())).getKey());
        assertNotNull(TtcHover.showText(rawLink.getStyle()));
    }

    @Test
    void fallbackStylesAccuracyAndMissingTimesSurviveCopy() {
        var styled = Component.translatableWithFallback("text.ae2craftingtime.unknown_key", "fallback")
                .withStyle(ChatFormatting.GREEN).append(Component.literal(" sibling"));
        var copied = TtcComponents.decorate(styled, true);
        assertEquals("fallback", TtcComponents.translation(copied).getFallback());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), copied.getStyle().getColor());
        assertEquals(styled.getSiblings(), copied.getSiblings());

        var summary = TtcComponents.decorate(Component.translatable("text.ae2craftingtime.chat.summary",
                Component.literal("item").withStyle(ChatFormatting.YELLOW), 3, "?"), true);
        var args = TtcComponents.translation(summary).getArgs();
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.YELLOW), ((Component) args[0]).getStyle().getColor());
        assertEquals("ℹ ", ((Component) args[2]).getSiblings().get(0).getString());

        var accuracy = TtcComponents.decorate(Component.translatable("text.ae2craftingtime.value.accuracy",
                1, 2, "10", "1", "+1.25", "100"), true);
        var accuracyArgs = TtcComponents.translation(accuracy).getArgs();
        assertEquals("⌚ ", ((Component) accuracyArgs[4]).getSiblings().get(0).getString());
        assertEquals("10", accuracyArgs[2]);
        assertEquals("100", accuracyArgs[5]);
    }

    @Test
    void stalledCompoundLineKeepsAquaValuesWithBothSettings() {
        var options = ClientOptionsRuntime.current().features();
        var original = options.enabled(OptionFeature.SHOW_EMOJI);
        var stats = new ProfileStats(4, 100, 0.2, 4, 100, ProfileUnit.ITEM);
        try {
            for (var show : new boolean[] {false, true}) {
                options.setEnabled(OptionFeature.SHOW_EMOJI, show);
                var line = TtcText.stallLines(2, 1, stats, new StallDiagnostic(960, 240, 1, 1, 4)).get(0);
                assertEquals("text.ae2craftingtime.stats.ttc", TtcComponents.translation(line).getKey());
                var parts = line.getSiblings();
                var offset = show ? 2 : 0;
                for (var index : new int[] {1, 5, 9}) {
                    var value = parts.get(index + offset);
                    assertEquals(TextColor.fromLegacyFormat(ChatFormatting.AQUA), value.getStyle().getColor());
                }
                if (show) {
                    assertEquals("ℹ ", parts.get(0).getString());
                    assertEquals("⌚ ", parts.get(3).getSiblings().get(0).getString());
                    assertEquals("⌚ ", parts.get(11).getSiblings().get(0).getString());
                }
            }
        } finally {
            options.setEnabled(OptionFeature.SHOW_EMOJI, original);
        }
    }
}
