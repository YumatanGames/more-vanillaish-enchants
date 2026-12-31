package com.morevanillaish.enchants.neoforge;

import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.MoreVanillaishEnchants;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * MineColonies' Enchanter makes books from fixed loot tables (minecolonies:recipes/enchanter1..5) that only contain
 * vanilla enchantments. This loot modifier sometimes swaps the book for an enchantment from the tag
 * more_vanillaish_enchants:minecolonies_enchanter_extras (treasure enchantments + this mod's enchantments),
 * at a level that scales with the Enchanter building level. Chances are in the config.
 */
public class EnchanterBookModifier extends LootModifier {
    public static final TagKey<Enchantment> EXTRAS =
            TagKey.create(Registries.ENCHANTMENT, MoreVanillaishEnchants.id("minecolonies_enchanter_extras"));

    public static final MapCodec<EnchanterBookModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(Codec.intRange(1, 5).fieldOf("building_level").forGetter(m -> m.buildingLevel))
            .apply(instance, EnchanterBookModifier::new));

    public static void register(IEventBus modBus) {
        DeferredRegister<MapCodec<? extends IGlobalLootModifier>> modifiers = DeferredRegister.create(
                NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MoreVanillaishEnchants.MOD_ID);
        modifiers.register("enchanter_extra_books", () -> CODEC);
        modifiers.register(modBus);
    }

    private final int buildingLevel;

    public EnchanterBookModifier(LootItemCondition[] conditions, int buildingLevel) {
        super(conditions);
        this.buildingLevel = buildingLevel;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (context.getRandom().nextDouble() >= Config.enchanterChance(buildingLevel)) {
            return loot;
        }
        int bookIndex = -1;
        for (int i = 0; i < loot.size(); i++) {
            if (loot.get(i).is(Items.ENCHANTED_BOOK)) {
                bookIndex = i;
                break;
            }
        }
        if (bookIndex < 0) {
            return loot;
        }
        List<Holder<Enchantment>> pool = new ArrayList<>();
        int totalWeight = 0;
        for (Holder<Enchantment> holder : context.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(EXTRAS).map(set -> (Iterable<Holder<Enchantment>>) set).orElse(List.of())) {
            if (!holder.is(EnchantmentTags.CURSE)) {
                pool.add(holder);
                totalWeight += Math.max(1, holder.value().getWeight());
            }
        }
        if (pool.isEmpty()) {
            return loot;
        }
        int roll = context.getRandom().nextInt(totalWeight);
        Holder<Enchantment> chosen = pool.get(0);
        for (Holder<Enchantment> holder : pool) {
            roll -= Math.max(1, holder.value().getWeight());
            if (roll < 0) {
                chosen = holder;
                break;
            }
        }
        int maxLevel = chosen.value().getMaxLevel();
        int level = Mth.clamp(Mth.ceil(maxLevel * buildingLevel / 5.0), 1, maxLevel);
        loot.set(bookIndex, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(chosen, level)));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
