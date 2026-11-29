package com.morevanillaish.enchants;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * More Vanilla(ish) Enchants.
 * <p>
 * The enchantments themselves are data files (data/more_vanillaish_enchants/enchantment/*.json), so they work with
 * enchanting tables, books, anvils, loot and villagers like any vanilla enchantment. This class registers what data
 * files cannot do on their own: the config, the "enabled" data condition, the double-jump network message, the MineColonies Enchanter loot modifier and the optional "Hunter's Mark vs Mending" datapack.
 */
@Mod(MoreVanillaishEnchants.MOD_ID)
public final class MoreVanillaishEnchants {
    public static final String MOD_ID = "more_vanillaish_enchants";

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MOD_ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    static {
        CONDITIONS.register("enabled", () -> EnabledCondition.CODEC);
        LOOT_MODIFIERS.register("enchanter_extra_books", () -> EnchanterBookModifier.CODEC);
    }

    public MoreVanillaishEnchants(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        CONDITIONS.register(modBus);
        com.morevanillaish.enchants.heads.MobHeads.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(DoubleJump::registerPayloads);
        modBus.addListener(MoreVanillaishEnchants::addPacks);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Adds the built-in "Hunter's Mark is incompatible with Mending" datapack when the config asks for it. */
    private static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA && Config.HUNTERS_MARK_EXCLUDES_MENDING.get()) {
            event.addPackFinders(id("datapacks/hunters_mark_excludes_mending"), PackType.SERVER_DATA,
                    Component.literal("Hunter's Mark vs Mending"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }
}
