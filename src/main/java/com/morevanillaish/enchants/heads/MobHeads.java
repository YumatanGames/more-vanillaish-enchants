package com.morevanillaish.enchants.heads;

import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.PushReaction;

/**
 * Mob heads for every mob, drawn live from the mob's own model and texture (no textures shipped).
 * One block/item, "mob_head"; which mob it is lives in the data component "more_vanillaish_enchants:mob"
 * (the mob's entity id plus its variant data, e.g. sheep colour or cat type).
 */
public final class MobHeads {
    // Filled in by the loader entry point.
    public static Supplier<MobHeadBlock> MOB_HEAD_BLOCK;
    public static Supplier<MobWallHeadBlock> MOB_WALL_HEAD_BLOCK;
    public static Supplier<MobHeadItem> MOB_HEAD_ITEM;
    public static Supplier<BlockEntityType<MobHeadBlockEntity>> MOB_HEAD_BLOCK_ENTITY;
    /** Which mob a head belongs to: entity id ("id") plus the variant data saved from the mob. */
    public static Supplier<DataComponentType<CustomData>> MOB;

    public static DataComponentType<CustomData> createComponent() {
        return DataComponentType.<CustomData>builder()
                .persistent(CustomData.CODEC)
                .networkSynchronized(CustomData.STREAM_CODEC)
                .build();
    }

    private static BlockBehaviour.Properties headProperties(String name) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .strength(1.0F)
                .sound(SoundType.WOOL)
                .instrument(NoteBlockInstrument.CUSTOM_HEAD) // note block below plays the mob's sound (MobHeadSounds)
                .noOcclusion()
                .forceSolidOn() // like vanilla heads: flowing water goes around them instead of washing them away
                .pushReaction(PushReaction.DESTROY);
        //? if >=1.21.11 {
        /*properties.setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                com.morevanillaish.enchants.MoreVanillaishEnchants.id(name)));
        *///?}
        return properties;
    }

    public static MobHeadBlock createFloorBlock() {
        return new MobHeadBlock(headProperties("mob_head"));
    }

    public static MobWallHeadBlock createWallBlock() {
        //? if <1.21.11 {
        return new MobWallHeadBlock(headProperties("mob_wall_head").dropsLike(MOB_HEAD_BLOCK.get()));
        //?} else {
        /*return new MobWallHeadBlock(headProperties("mob_wall_head").overrideLootTable(MOB_HEAD_BLOCK.get().getLootTable())
                .overrideDescription(MOB_HEAD_BLOCK.get().getDescriptionId()));
        *///?}
    }

    public static MobHeadItem createItem() {
        Item.Properties properties = new Item.Properties().rarity(Rarity.UNCOMMON);
        //? if >=1.21.11 {
        /*properties.useBlockDescriptionPrefix().equippableUnswappable(net.minecraft.world.entity.EquipmentSlot.HEAD)
                .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,
                        com.morevanillaish.enchants.MoreVanillaishEnchants.id("mob_head")));
        *///?}
        return new MobHeadItem(MOB_HEAD_BLOCK.get(), MOB_WALL_HEAD_BLOCK.get(), properties);
    }

    //? if <1.21.11 {
    public static BlockEntityType<MobHeadBlockEntity> createBlockEntityType() {
        return BlockEntityType.Builder.of(MobHeadBlockEntity::new, MOB_HEAD_BLOCK.get(), MOB_WALL_HEAD_BLOCK.get()).build(null);
    }
    //?}

    /**
     * Creative tab with a head for every mob that has a spawn egg (modded mobs included), except mobs that already
     * have a head item of their own (the vanilla skulls and dragon head, or whatever the Vorpal config lists).
     */
    public static CreativeModeTab createTab(CreativeModeTab.Builder builder) {
        return builder
                    .title(Component.translatable("itemGroup.more_vanillaish_enchants.mob_heads"))
                    .icon(() -> MobHeadData.create(EntityType.COW))
                    .displayItems((parameters, output) -> {
                        java.util.Set<String> ownHeads = new java.util.HashSet<>();
                        for (String entry : com.morevanillaish.enchants.Config.VORPAL_HEADS.get()) {
                            int eq = entry.indexOf('=');
                            if (eq > 0) {
                                ownHeads.add(entry.substring(0, eq).trim());
                            }
                        }
                        //? if <1.21.11 {
                        for (SpawnEggItem egg : SpawnEggItem.eggs()) {
                            EntityType<?> type = egg.getType(new ItemStack(egg));
                            if (!ownHeads.contains(EntityType.getKey(type).toString())) {
                                output.accept(MobHeadData.create(type));
                            }
                        }
                        //?} else {
                        /*for (EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
                            if (hasSpawnEgg(type) && !ownHeads.contains(EntityType.getKey(type).toString())) {
                                output.accept(MobHeadData.create(type));
                            }
                        }
                        *///?}
                    })
                    .build();
    }

    //? if >=1.21.11 && <26.1 {
    /*private static boolean hasSpawnEgg(EntityType<?> type) {
        return SpawnEggItem.byId(type) != null;
    }
    *///?}
    //? if >=26.1 {
    /*private static boolean hasSpawnEgg(EntityType<?> type) {
        return SpawnEggItem.byId(type).isPresent();
    }
    *///?}

    private MobHeads() {
    }
}
