package com.morevanillaish.enchants.heads;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;

/** The mob head item: "Cow Head", "Wolf Head"... Placeable on the floor or a wall like a skull, and wearable. */
public class MobHeadItem extends StandingAndWallBlockItem implements Equipable {
    public MobHeadItem(Block floorBlock, Block wallBlock, Properties properties) {
        super(floorBlock, wallBlock, properties, Direction.DOWN);
    }

    @Override
    public Component getName(ItemStack stack) {
        return MobHeadData.type(MobHeadData.data(stack))
                .<Component>map(type -> Component.translatable("block.more_vanillaish_enchants.mob_head.named", type.getDescription()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }
}
