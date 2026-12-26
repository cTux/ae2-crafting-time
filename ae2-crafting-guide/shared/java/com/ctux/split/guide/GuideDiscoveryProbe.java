package com.ctux.split.guide;

/** Records the actual optional JEI registration callbacks for native evidence. */
public final class GuideDiscoveryProbe {
    private static volatile boolean subtype;
    private static volatile boolean extraIngredient;

    private GuideDiscoveryProbe() { }

    public static void subtypeRegistered() { subtype = true; }
    public static void extraIngredientRegistered() { extraIngredient = true; }
    public static boolean observed() { return subtype && extraIngredient; }
}
