package com.morevanillaish.enchants.fabric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;

/** Data-file condition "more_vanillaish_enchants:enabled", so a disabled enchantment never gets registered. */
public record EnabledResourceCondition(String enchantment) implements ResourceCondition {
    public static final MapCodec<EnabledResourceCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("enchantment").forGetter(EnabledResourceCondition::enchantment)
    ).apply(instance, EnabledResourceCondition::new));

    public static final ResourceConditionType<EnabledResourceCondition> TYPE =
            ResourceConditionType.create(MoreVanillaishEnchants.id("enabled"), CODEC);

    @Override
    public ResourceConditionType<?> getType() {
        return TYPE;
    }

    @Override
    //? if <1.21.11 {
    public boolean test(net.minecraft.core.HolderLookup.Provider registries) {
    //?} else {
    /*public boolean test(net.minecraft.resources.RegistryOps.RegistryInfoLookup registries) {
    *///?}
        return Config.isEnabled(enchantment);
    }
}
