package com.morevanillaish.enchants.heads;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** The mob head item: "Cow Head", "Wolf Head"... Placeable like a skull and wearable on the head. */
public class MobHeadItem extends BlockItem implements Equipable {
    public MobHeadItem(Block block, Properties properties) {
        super(block, properties);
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
