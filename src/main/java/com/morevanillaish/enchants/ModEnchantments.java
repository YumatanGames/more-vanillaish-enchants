package com.morevanillaish.enchants;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/** Keys for the data-driven enchantments, plus a helper to read an item's level of one of them. */
public final class ModEnchantments {
    public static final ResourceKey<Enchantment> PROSPECTOR = key("prospector");
    public static final ResourceKey<Enchantment> HUNTERS_MARK = key("hunters_mark");
    public static final ResourceKey<Enchantment> HORSEMANS_EDGE = key("horsemans_edge");
    public static final ResourceKey<Enchantment> DOUBLE_JUMP = key("double_jump");
    public static final ResourceKey<Enchantment> VORPAL = key("vorpal");

    /** Armor in this tag is too heavy to double jump in (empty by default; modpacks add to it). */
    public static final TagKey<Item> PREVENTS_DOUBLE_JUMP =
            TagKey.create(Registries.ITEM, MoreVanillaishEnchants.id("prevents_double_jump"));

    private ModEnchantments() {
    }

    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, MoreVanillaishEnchants.id(path));
    }

    /** Level of the given enchantment on the stack, or 0 (also 0 if a datapack removed the enchantment). */
    public static int level(Level level, ResourceKey<Enchantment> key, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
                .orElse(0);
    }

    /** True if any worn armor piece is tagged as too heavy for double jumping. */
    public static boolean wearsTooHeavyArmor(LivingEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (entity.getItemBySlot(slot).is(PREVENTS_DOUBLE_JUMP)) {
                return true;
            }
        }
        return false;
    }
}
