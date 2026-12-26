package com.ctux.split.guide;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

@Mod("ae2craftingguide")
public final class Bootstrap {
    public Bootstrap() {
        LoggerFactory.getLogger("ae2craftingguide").info(
                "AE2 split bootstrap: ae2craftingguide {}", GuideVersion.VALUE);
    }
}
