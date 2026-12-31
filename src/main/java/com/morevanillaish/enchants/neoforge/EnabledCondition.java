package com.morevanillaish.enchants.neoforge;

import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.MoreVanillaishEnchants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Data-file condition: {"type": "more_vanillaish_enchants:enabled", "enchantment": "prospector"}.
 * Used on the enchantment files so a disabled enchantment never gets registered.
 */
public record EnabledCondition(String enchantment) implements ICondition {
    public static final MapCodec<EnabledCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("enchantment").forGetter(EnabledCondition::enchantment)
    ).apply(instance, EnabledCondition::new));

    @Override
    public boolean test(IContext context) {
        return Config.isEnabled(enchantment);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
