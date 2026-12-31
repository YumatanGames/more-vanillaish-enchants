package com.morevanillaish.enchants.fabric;

import java.util.function.Supplier;

import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.heads.MobHeads;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

final class FabricHeads {
    private FabricHeads() {
    }

    private static <T> Supplier<T> register(Registry<? super T> registry, String name, T value) {
        Registry.register(registry, MoreVanillaishEnchants.id(name), value);
        return () -> value;
    }

    static void register() {
        MobHeads.MOB = register(BuiltInRegistries.DATA_COMPONENT_TYPE, "mob", MobHeads.createComponent());
        MobHeads.MOB_HEAD_BLOCK = register(BuiltInRegistries.BLOCK, "mob_head", MobHeads.createFloorBlock());
        MobHeads.MOB_WALL_HEAD_BLOCK = register(BuiltInRegistries.BLOCK, "mob_wall_head", MobHeads.createWallBlock());
        MobHeads.MOB_HEAD_ITEM = register(BuiltInRegistries.ITEM, "mob_head", MobHeads.createItem());
        ((BlockItem) MobHeads.MOB_HEAD_ITEM.get()).registerBlocks(Item.BY_BLOCK, MobHeads.MOB_HEAD_ITEM.get());
        //? if <1.21.11 {
        MobHeads.MOB_HEAD_BLOCK_ENTITY = register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mob_head", MobHeads.createBlockEntityType());
        //?} else {
        /*MobHeads.MOB_HEAD_BLOCK_ENTITY = register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "mob_head",
                net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(
                        com.morevanillaish.enchants.heads.MobHeadBlockEntity::new,
                        MobHeads.MOB_HEAD_BLOCK.get(), MobHeads.MOB_WALL_HEAD_BLOCK.get()).build());
        *///?}
        //? if <26.1 {
        register(BuiltInRegistries.CREATIVE_MODE_TAB, "mob_heads",
                MobHeads.createTab(net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder()));
        //?} else {
        /*register(BuiltInRegistries.CREATIVE_MODE_TAB, "mob_heads",
                MobHeads.createTab(net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()));
        *///?}
    }
}
