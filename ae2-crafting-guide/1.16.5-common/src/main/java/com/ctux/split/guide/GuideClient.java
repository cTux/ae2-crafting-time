package com.ctux.split.guide;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

final class GuideClient {

    static void open(Predicate<String> installed) {
        Minecraft client = Minecraft.getInstance();
        ArrayList<FormattedText> pages = new ArrayList<FormattedText>();
        String prefix = "guide.ae2craftingtime.";
        var contents = new TranslatableComponent(prefix + "index").append("\n\n");
        pages.add(contents);
        for (String chapter :
                new String[] {"core", "time", "controls", "warnings", "monitor", "debug"}) {
            String owner =
                    switch (chapter) {
                        case "monitor" -> "ae2issuesmonitor";
                        case "time", "controls", "warnings" -> "ae2craftingtime";
                        default -> "ae2crafting" + chapter;
                    };
            if (!installed.test(owner)) continue;
            var link =
                    new ClickEvent(
                            ClickEvent.Action.CHANGE_PAGE, Integer.toString(pages.size() + 1));
            var title = prefix + chapter + ".title";
            contents.append(
                            new TranslatableComponent(title)
                                    .withStyle(
                                            style ->
                                                    style.withUnderlined(true)
                                                            .withClickEvent(link)))
                    .append("\n");
            var text =
                    new TranslatableComponent(title)
                            .append("\n\n")
                            .append(new TranslatableComponent(prefix + chapter));
            List<FormattedText> lines =
                    client.font.getSplitter().splitLines(text, 114, Style.EMPTY);
            for (int start = 0; start < lines.size(); start += 12) {
                ArrayList<FormattedText> page = new ArrayList<FormattedText>();
                for (FormattedText line :
                        lines.subList(start, Math.min(start + 12, lines.size()))) {
                    page.add(line);
                    page.add(FormattedText.of("\n"));
                }
                page.add(new TextComponent("\n"));
                page.add(
                        new TranslatableComponent(prefix + "index")
                                .withStyle(
                                        style ->
                                                style.withUnderlined(true)
                                                        .withClickEvent(
                                                                new ClickEvent(
                                                                        ClickEvent.Action
                                                                                .CHANGE_PAGE,
                                                                        "1"))));
                pages.add(FormattedText.composite(page));
            }
        }
        DebugHub.emit(
                DebugEvent.Side.CLIENT,
                () ->
                        DebugEvent.of(
                                DebugEvent.Side.CLIENT,
                                DebugEvent.Module.GUIDE,
                                DebugEvent.Kind.GUIDE_CHAPTER,
                                null,
                                "ae2craftingguide:index",
                                DebugEvent.Outcome.AVAILABLE));
        client.setScreen(
                new BookViewScreen(
                        new BookViewScreen.BookAccess() {
                            public int getPageCount() {
                                return pages.size();
                            }

                            public FormattedText getPageRaw(int index) {
                                return pages.get(index);
                            }
                        }));
    }
}
