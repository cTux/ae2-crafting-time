package com.ctux.split.guide;

import java.util.ArrayList;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.TranslatableComponent;

final class GuideClient {

    static void open(Predicate<String> installed) {
        Minecraft client = Minecraft.getInstance();
        ArrayList<FormattedText> pages = new ArrayList<FormattedText>();
        for (String chapter : new String[] {"core", "time", "monitor", "debug"}) {
            String mod = chapter.equals("monitor") ? "ae2issuesmonitor" : "ae2crafting" + chapter;
            if (!installed.test(mod)) continue;
            TranslatableComponent text =
                    new TranslatableComponent("guide.ae2craftingtime." + chapter);
            java.util.List<FormattedText> lines =
                    client.font
                            .getSplitter()
                            .splitLines(text, 114, net.minecraft.network.chat.Style.EMPTY);
            for (int start = 0; start < lines.size(); start += 14) {
                ArrayList<FormattedText> page = new ArrayList<FormattedText>();
                for (FormattedText line :
                        lines.subList(start, Math.min(start + 14, lines.size()))) {
                    page.add(line);
                    page.add(FormattedText.of("\n"));
                }
                pages.add(FormattedText.composite(page));
            }
        }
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
