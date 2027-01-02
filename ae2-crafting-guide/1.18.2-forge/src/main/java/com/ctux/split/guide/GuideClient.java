package com.ctux.split.guide;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.fml.ModList;

final class GuideClient {
    static void initialize() {}

    static void open() {
        var client = Minecraft.getInstance();
        var pages = new ArrayList<FormattedText>();
        for (String chapter : new String[] {"core", "time", "monitor", "debug"}) {
            String mod = chapter.equals("monitor") ? "ae2issuesmonitor" : "ae2crafting" + chapter;
            if (!ModList.get().isLoaded(mod)) continue;
            var text = new TranslatableComponent("guide.ae2craftingtime." + chapter);
            var lines =
                    client.font
                            .getSplitter()
                            .splitLines(text, 114, net.minecraft.network.chat.Style.EMPTY);
            for (int start = 0; start < lines.size(); start += 14) {
                var page = new ArrayList<FormattedText>();
                for (var line : lines.subList(start, Math.min(start + 14, lines.size()))) {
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
