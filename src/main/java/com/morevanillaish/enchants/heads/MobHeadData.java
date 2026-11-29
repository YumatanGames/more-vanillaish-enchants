package com.morevanillaish.enchants.heads;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Unit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Creating mob-head items and reading which mob they belong to. */
public final class MobHeadData {
    /**
     * Saved entity data that has nothing to do with how the mob looks. Removed so heads stay small and stack better;
     * everything else (variant, colour, type, profession, age...) is kept so the head looks like the mob it came from.
     */
    private static final List<String> NOT_LOOKS = List.of(
            "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown", "UUID",
            "Invulnerable", "Health", "HurtTime", "HurtByTimestamp", "DeathTime", "AbsorptionAmount", "Attributes",
            "active_effects", "Brain", "HandItems", "ArmorItems", "HandDropChances", "ArmorDropChances",
            "body_armor_item", "body_armor_drop_chance", "leash", "Leash", "LeftHanded", "CanPickUpLoot",
            "PersistenceRequired", "Inventory", "Items", "Offers", "Gossips", "Xp", "LastRestock", "LastGossipDecay",
            "RestocksToday", "Passengers", "NeoForgeData", "neoforge:attachments", "Tags", "FallFlying", "SleepingX",
            "SleepingY", "SleepingZ", "InLove", "LoveCause", "ForcedAge", "AngerTime", "AngryAt", "Owner",
            "Sitting", "Trusting", "HomePosX", "HomePosY", "HomePosZ", "TravelPosX", "TravelPosY", "TravelPosZ",
            "Bred", "EatingHaystack", "Temper", "SaddleItem", "DecorItem", "ChestedHorse", "Paper",
            "CustomName", "CustomNameVisible", "Silent", "NoGravity", "Glowing", "TicksFrozen", "HasVisualFire",
            "data", "DespawnDelay", "WanderTarget", "spawn_data", "listener", "anger", "Saddle", "attributes");

    /** Stands in for a tamed mob's owner, so collars show without storing anyone's player id. */
    private static final UUID TAMED_PLACEHOLDER = new UUID(0L, 1L);

    private MobHeadData() {
    }

    public static ItemStack create(EntityType<?> type) {
        CompoundTag data = new CompoundTag();
        data.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        return create(data);
    }

    public static ItemStack create(CompoundTag data) {
        ItemStack stack = new ItemStack(MobHeads.MOB_HEAD_ITEM.get());
        stack.set(MobHeads.MOB.get(), CustomData.of(data));
        if (fireImmune(data)) {
            stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE); // like netherite: floats on lava, never burns
        }
        return stack;
    }

    /** Heads of fire-immune mobs (blaze, magma cube, strider, ghast, wither skeleton, modded fire mobs...) are lava-proof. */
    public static boolean fireImmune(CompoundTag data) {
        return type(data).map(EntityType::fireImmune).orElse(false);
    }

    /** A head of this exact mob, keeping how it looks (variant, colour, age...). */
    public static ItemStack fromEntity(LivingEntity entity) {
        CompoundTag data = new CompoundTag();
        entity.saveWithoutId(data);
        boolean tamed = data.hasUUID("Owner");
        NOT_LOOKS.forEach(data::remove);
        if (tamed) {
            data.putUUID("Owner", TAMED_PLACEHOLDER); // tamed wolves and cats wear their collar; no real player id stored
        }
        data.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        return create(data);
    }

    public static CompoundTag data(ItemStack stack) {
        CustomData data = stack.get(MobHeads.MOB.get());
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static Optional<EntityType<?>> type(CompoundTag data) {
        return data.contains("id") ? EntityType.by(data) : Optional.empty();
    }
}
