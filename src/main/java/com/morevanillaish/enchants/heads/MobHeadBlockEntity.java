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

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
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
                builder.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE); // broken heads of fire mobs stay lava-proof
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("mob");
    }
}
