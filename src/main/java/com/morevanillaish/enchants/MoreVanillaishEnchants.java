package com.morevanillaish.enchants;

import net.minecraft.resources.ResourceLocation;

/**
 * More Vanilla(ish) Enchants.
 * <p>
 * The enchantments themselves are data files (data/more_vanillaish_enchants/enchantment/*.json), so they work with
 * enchanting tables, books, anvils, loot and villagers like any vanilla enchantment. The loader entry points
 * (neoforge/NeoForgeMod, fabric/FabricMod) register what data files cannot do on their own.
 */
public final class MoreVanillaishEnchants {
    public static final String MOD_ID = "more_vanillaish_enchants";

    private MoreVanillaishEnchants() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
