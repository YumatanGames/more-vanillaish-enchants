package com.morevanillaish.enchants.heads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.morevanillaish.enchants.heads.MobHeadBlock;
import com.morevanillaish.enchants.heads.MobHeadBlockEntity;
import com.morevanillaish.enchants.heads.MobHeadData;
import com.morevanillaish.enchants.heads.MobWallHeadBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;

/** The placed-block renderer and the item renderer (hand, inventory, worn on the head), shared by both loaders. */
public final class MobHeadRenderers {
    private MobHeadRenderers() {
    }

    /** Placed heads: rotated like skulls (16 steps). */
    public static final class Block implements BlockEntityRenderer<MobHeadBlockEntity> {
        @Override
        public void render(MobHeadBlockEntity head, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            BlockState state = head.getBlockState();
            if (state.getBlock() instanceof MobWallHeadBlock) {
                Direction facing = state.getValue(MobWallHeadBlock.FACING);
                MobHeadRender.render(head.mob(), facing.toYRot(), facing, false, pose, buffers, light);
            } else {
                float yRot = RotationSegment.convertToDegrees(state.getValue(MobHeadBlock.ROTATION));
                MobHeadRender.render(head.mob(), yRot, null, false, pose, buffers, light);
            }
        }
    }

    /** Items: uses the skull item transforms (models/item/mob_head.json), so it sits like a vanilla head. */
    public static void renderItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean small = context == ItemDisplayContext.GUI || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED;
        MobHeadRender.render(MobHeadData.data(stack), 180.0F, null, small, pose, buffers, light);
    }
}
