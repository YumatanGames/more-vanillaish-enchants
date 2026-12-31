package com.morevanillaish.enchants.heads;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers which mob a placed head belongs to (copied to and from the item's "mob" data component). */
public class MobHeadBlockEntity extends BlockEntity {
    private CompoundTag mob = new CompoundTag();

    public MobHeadBlockEntity(BlockPos pos, BlockState state) {
        super(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(), pos, state);
    }

    public CompoundTag mob() {
        return mob;
    }

//? if <1.21.11 {
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("mob", mob.copy());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mob = tag.getCompound("mob");
    }
//?} else {
/*    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.store("mob", CompoundTag.CODEC, mob);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        mob = input.read("mob", CompoundTag.CODEC).orElseGet(CompoundTag::new);
    }
*///?}

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    //? if <1.21.11 {
    protected void applyImplicitComponents(DataComponentInput input) {
    //?} else {
    /*protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
    *///?}
        super.applyImplicitComponents(input);
        CustomData data = input.get(MobHeads.MOB.get());
        if (data != null) {
            mob = data.copyTag();
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!mob.isEmpty()) {
            builder.set(MobHeads.MOB.get(), CustomData.of(mob));
            if (MobHeadData.fireImmune(mob)) {
                //? if <1.21.11 {
                builder.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE); // broken heads of fire mobs stay lava-proof
                //?} else {
                /*builder.set(DataComponents.DAMAGE_RESISTANT, MobHeadData.fireResistance()); // broken heads of fire mobs stay lava-proof
                *///?}
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    //? if <1.21.11 {
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("mob");
    //?} else {
    /*public void removeComponentsFromTag(net.minecraft.world.level.storage.ValueOutput output) {
        output.discard("mob");
    *///?}
    }
}
