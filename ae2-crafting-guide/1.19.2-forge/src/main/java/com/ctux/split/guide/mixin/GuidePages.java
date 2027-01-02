package com.ctux.split.guide.mixin;

import appeng.client.guidebook.compiler.PageCompiler;
import appeng.client.guidebook.compiler.ParsedGuidePage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "appeng.client.guidebook.Guide$ReloadListener", remap = false)
abstract class GuidePages {
    @ModifyVariable(method = "apply", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private Map<ResourceLocation, ParsedGuidePage> craftingGuidePages(
            Map<ResourceLocation, ParsedGuidePage> pages) throws IOException {
        var home = new ResourceLocation("ae2craftingguide", "index.md");
        if (!pages.containsKey(home)) return pages;
        var selected = new LinkedHashMap<>(pages);
        boolean uk = Minecraft.getInstance().options.languageCode.equals("uk_ua");
        StringBuilder index =
                new StringBuilder(
                        uk ? "# Посібник AE2 Crafting Time\n\n" : "# AE2 Crafting Time Guide\n\n");
        for (String chapter : new String[] {"core", "time", "monitor", "debug"}) {
            var id = new ResourceLocation("ae2craftingguide", chapter + ".md");
            var translated = new ResourceLocation("ae2craftingguide", "_uk_ua/" + id.getPath());
            selected.remove(translated);
            String module =
                    chapter.equals("monitor") ? "ae2issuesmonitor" : "ae2crafting" + chapter;
            if (!ModList.get().isLoaded(module)) {
                selected.remove(id);
                continue;
            }
            String title =
                    switch (chapter) {
                        case "core" -> uk ? "Збір даних і рецепт" : "Learning and book recipe";
                        case "time" -> uk ? "Прогноз часу" : "Crafting estimates";
                        case "monitor" -> uk ? "Монітор проблем" : "Issues Monitor";
                        default -> uk ? "Діагностика" : "Debug logs";
                    };
            index.append("- [").append(title).append("](").append(id.getPath()).append(")\n");
            if (uk) {
                try (var stream =
                        Minecraft.getInstance()
                                .getResourceManager()
                                .open(
                                        new ResourceLocation(
                                                "ae2craftingguide",
                                                "craftingguide/" + translated.getPath()))) {
                    selected.put(id, PageCompiler.parse("ae2craftingguide", id, stream));
                }
            }
        }
        selected.put(
                home,
                PageCompiler.parse(
                        "ae2craftingguide",
                        home,
                        new ByteArrayInputStream(
                                index.toString().getBytes(StandardCharsets.UTF_8))));
        return selected;
    }
}
