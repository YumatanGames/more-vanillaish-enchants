package com.morevanillaish.enchants.neoforge;

import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.heads.MobHeads;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class NeoForgeHeads {
    private NeoForgeHeads() {
    }

    static void register(IEventBus modBus) {
        var blocks = DeferredRegister.create(Registries.BLOCK, MoreVanillaishEnchants.MOD_ID);
        var items = DeferredRegister.create(Registries.ITEM, MoreVanillaishEnchants.MOD_ID);
        var blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MoreVanillaishEnchants.MOD_ID);
        var components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MoreVanillaishEnchants.MOD_ID);
        var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MoreVanillaishEnchants.MOD_ID);

        MobHeads.MOB = components.register("mob", MobHeads::createComponent);
        MobHeads.MOB_HEAD_BLOCK = blocks.register("mob_head", MobHeads::createFloorBlock);
        MobHeads.MOB_WALL_HEAD_BLOCK = blocks.register("mob_wall_head", MobHeads::createWallBlock);
        MobHeads.MOB_HEAD_ITEM = items.register("mob_head", MobHeads::createItem);
        //? if <1.21.11 {
        MobHeads.MOB_HEAD_BLOCK_ENTITY = blockEntities.register("mob_head", MobHeads::createBlockEntityType);
        //?} else {
        /*MobHeads.MOB_HEAD_BLOCK_ENTITY = blockEntities.register("mob_head", () -> new net.minecraft.world.level.block.entity.BlockEntityType<>(
                com.morevanillaish.enchants.heads.MobHeadBlockEntity::new, MobHeads.MOB_HEAD_BLOCK.get(), MobHeads.MOB_WALL_HEAD_BLOCK.get()));
        *///?}
        tabs.register("mob_heads", () -> MobHeads.createTab(net.minecraft.world.item.CreativeModeTab.builder()));

        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);
        components.register(modBus);
        tabs.register(modBus);
    }
}
