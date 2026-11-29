package com.morevanillaish.enchants.heads;

import com.morevanillaish.enchants.MoreVanillaishEnchants;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Mob heads for every mob, drawn live from the mob's own model and texture (no textures shipped).
 * One block/item, "mob_head"; which mob it is lives in the data component "more_vanillaish_enchants:mob"
 * (the mob's entity id plus its variant data, e.g. sheep colour or cat type).
 */
public final class MobHeads {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MoreVanillaishEnchants.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MoreVanillaishEnchants.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MoreVanillaishEnchants.MOD_ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MoreVanillaishEnchants.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MoreVanillaishEnchants.MOD_ID);

    /** Which mob a head belongs to: entity id ("id") plus the variant data saved from the mob. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> MOB =
            COMPONENTS.registerComponentType("mob", builder -> builder
                    .persistent(CustomData.CODEC)
                    .networkSynchronized(CustomData.STREAM_CODEC));

    private static BlockBehaviour.Properties headProperties() {
        return BlockBehaviour.Properties.of()
                .strength(1.0F)
                .sound(SoundType.WOOL)
                .instrument(NoteBlockInstrument.CUSTOM_HEAD) // note block below plays the mob's sound (MobHeadSounds)
                .noOcclusion()
                .forceSolidOn() // like vanilla heads: flowing water goes around them instead of washing them away
                .pushReaction(PushReaction.DESTROY);
    }

    public static final DeferredBlock<MobHeadBlock> MOB_HEAD_BLOCK = BLOCKS.register("mob_head",
            () -> new MobHeadBlock(headProperties()));

    public static final DeferredBlock<MobWallHeadBlock> MOB_WALL_HEAD_BLOCK = BLOCKS.register("mob_wall_head",
            () -> new MobWallHeadBlock(headProperties().lootFrom(MOB_HEAD_BLOCK)));

    public static final DeferredItem<MobHeadItem> MOB_HEAD_ITEM = ITEMS.register("mob_head",
            () -> new MobHeadItem(MOB_HEAD_BLOCK.get(), MOB_WALL_HEAD_BLOCK.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobHeadBlockEntity>> MOB_HEAD_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("mob_head",
                    () -> BlockEntityType.Builder.of(MobHeadBlockEntity::new, MOB_HEAD_BLOCK.get(), MOB_WALL_HEAD_BLOCK.get()).build(null));

    /**
     * Creative tab with a head for every mob that has a spawn egg (modded mobs included), except mobs that already
     * have a head item of their own (the vanilla skulls and dragon head, or whatever the Vorpal config lists).
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("mob_heads",
            () -> CreativeModeTab.builder()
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
                        for (SpawnEggItem egg : SpawnEggItem.eggs()) {
                            EntityType<?> type = egg.getType(new ItemStack(egg));
                            if (!ownHeads.contains(EntityType.getKey(type).toString())) {
                                output.accept(MobHeadData.create(type));
                            }
                        }
                    })
                    .build());

    private MobHeads() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
    }
}
