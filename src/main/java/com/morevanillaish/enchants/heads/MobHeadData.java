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
            "equipment", "drop_chances", "fall_distance", "data", "DespawnDelay", "WanderTarget", "spawn_data", "listener", "anger", "Saddle", "attributes",
            // names used by newer Minecraft versions
            "invulnerable_time", "current_impulse_context_reset_grace_time", "current_explosion_impact_pos",
            "last_hurt_by_player", "last_hurt_by_player_memory_time", "last_hurt_by_mob", "ticks_since_last_hurt_by_mob",
            "locator_bar_icon", "home_radius", "home_pos", "DeathLootTableSeed", "AgeLocked", "anger_end_time", "angry_at");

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
            //? if <1.21.11 {
            stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE); // like netherite: floats on lava, never burns
            //?} else {
            /*stack.set(DataComponents.DAMAGE_RESISTANT, fireResistance()); // like netherite: floats on lava, never burns
            *///?}
        }
        return stack;
    }

    /** Heads of fire-immune mobs (blaze, magma cube, strider, ghast, wither skeleton, modded fire mobs...) are lava-proof. */
    public static boolean fireImmune(CompoundTag data) {
        return type(data).map(EntityType::fireImmune).orElse(false);
    }

    /** A head of this exact mob, keeping how it looks (variant, colour, age...). */
    public static ItemStack fromEntity(LivingEntity entity) {
//? if <1.21.11 {
        CompoundTag data = new CompoundTag();
        entity.saveWithoutId(data);
        boolean tamed = data.hasUUID("Owner");
//?} else {
/*        net.minecraft.world.level.storage.TagValueOutput output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        CompoundTag data = output.buildResult();
        boolean tamed = data.contains("Owner");
*///?}
        NOT_LOOKS.forEach(data::remove);
        if (tamed) {
//? if <1.21.11 {
            data.putUUID("Owner", TAMED_PLACEHOLDER); // tamed wolves and cats wear their collar; no real player id stored
//?} else {
/*            data.putIntArray("Owner", net.minecraft.core.UUIDUtil.uuidToIntArray(TAMED_PLACEHOLDER));
*///?}
        }
        data.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        return create(data);
    }

    public static CompoundTag data(ItemStack stack) {
        CustomData data = stack.get(MobHeads.MOB.get());
        return data == null ? new CompoundTag() : data.copyTag();
    }

//? if <1.21.11 {
    public static Optional<EntityType<?>> type(CompoundTag data) {
        return data.contains("id") ? EntityType.by(data) : Optional.empty();
    }

    /** The mob a head belongs to, recreated from the saved data (not added to the world). */
    public static net.minecraft.world.entity.Entity standIn(CompoundTag data, net.minecraft.world.level.Level level) {
        return EntityType.create(data, level).orElse(null);
    }
//?} else {
/*    public static Optional<EntityType<?>> type(CompoundTag data) {
        String id = data.getStringOr("id", "");
        net.minecraft.resources.Identifier key = net.minecraft.resources.Identifier.tryParse(id);
        return id.isEmpty() || key == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(key);
    }

    // the very component netherite has
    public static net.minecraft.world.item.component.DamageResistant fireResistance() {
        return net.minecraft.world.item.Items.NETHERITE_INGOT.getDefaultInstance().get(DataComponents.DAMAGE_RESISTANT);
    }
*///?}

//? if >=1.21.11 <26.4 {
/*    public static net.minecraft.world.entity.Entity standIn(CompoundTag data, net.minecraft.world.level.Level level) {
        EntityType<?> type = type(data).orElse(null);
        return type == null ? null : EntityType.create(type, net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), data), level,
                net.minecraft.world.entity.EntitySpawnReason.LOAD).orElse(null);
    }
*///?}

//? if >=26.4 {
/*    // since 26.4 a mob that can't spawn on Peaceful isn't made at all there, unless the checks are left out
    public static net.minecraft.world.entity.Entity standIn(CompoundTag data, net.minecraft.world.level.Level level) {
        return type(data).isEmpty() ? null : EntityType.create(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), data), level,
                new net.minecraft.world.entity.EntitySpawnRequest(net.minecraft.world.entity.EntitySpawnReason.LOAD, true)).orElse(null);
    }
*///?}
}
