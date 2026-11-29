package com.morevanillaish.enchants.heads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.heads.MobHeadBlock;
import com.morevanillaish.enchants.heads.MobHeadBlockEntity;
import com.morevanillaish.enchants.heads.MobHeadData;
import com.morevanillaish.enchants.heads.MobHeads;
import com.morevanillaish.enchants.heads.MobWallHeadBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client setup for mob heads: the placed-block renderer and the item renderer (hand, inventory, worn on the head). */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID, value = Dist.CLIENT)
public final class MobHeadClient {
    private MobHeadClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(), context -> new BlockRenderer());
    }

    @SubscribeEvent
    public static void registerItemRenderer(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new ItemRenderer();
                }
                return renderer;
            }
        }, MobHeads.MOB_HEAD_ITEM.get());
    }

    /** Placed heads: rotated like skulls (16 steps). */
    private static final class BlockRenderer implements BlockEntityRenderer<MobHeadBlockEntity> {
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
    private static final class ItemRenderer extends BlockEntityWithoutLevelRenderer {
        ItemRenderer() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            boolean small = context == ItemDisplayContext.GUI || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED;
            MobHeadRender.render(MobHeadData.data(stack), 180.0F, null, small, pose, buffers, light);
        }
    }
}
