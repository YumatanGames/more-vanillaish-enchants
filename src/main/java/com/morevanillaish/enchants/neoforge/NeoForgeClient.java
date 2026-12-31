package com.morevanillaish.enchants.neoforge;

import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.client.DoubleJumpClient;
import com.morevanillaish.enchants.heads.MobHeads;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//? if <26.4
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeClient {
    private NeoForgeClient() {
    }

    @SubscribeEvent
    public static void onClientTickStart(ClientTickEvent.Pre event) {
        DoubleJumpClient.tickStart();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        //? if <1.21.11 {
        DoubleJumpClient.tickEnd(net.neoforged.neoforge.network.PacketDistributor::sendToServer);
        //?} else {
        /*DoubleJumpClient.tickEnd(net.neoforged.neoforge.client.network.ClientPacketDistributor::sendToServer);
        *///?}
    }

    //? if <1.21.11 {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(),
                context -> new com.morevanillaish.enchants.heads.client.MobHeadRenderers.Block());
    }

    @SubscribeEvent
    public static void registerItemRenderer(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer(
                            net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                            net.minecraft.client.Minecraft.getInstance().getEntityModels()) {
                        @Override
                        public void renderByItem(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.ItemDisplayContext context,
                                                 com.mojang.blaze3d.vertex.PoseStack pose,
                                                 net.minecraft.client.renderer.MultiBufferSource buffers, int light, int overlay) {
                            com.morevanillaish.enchants.heads.client.MobHeadRenderers.renderItem(stack, context, pose, buffers, light);
                        }
                    };
                }
                return renderer;
            }
        }, MobHeads.MOB_HEAD_ITEM.get());
    }
    //?}

    //? if >=1.21.11 && <26.4 {
    /*@SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(),
                context -> new com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Block());
    }
    *///?}

    //? if >=1.21.11 && <26.4 {
    /*@SubscribeEvent
    public static void registerItemRenderer(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        event.register(MoreVanillaishEnchants.id("mob_head"),
                com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Unbaked.CODEC);
    }
    *///?}

    //? if >=26.4 {
    /*@SubscribeEvent
    public static void registerItemRenderer(net.neoforged.neoforge.registries.RegisterEvent event) {
        event.register(net.minecraft.client.core.registries.ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE,
                MoreVanillaishEnchants.id("mob_head"),
                () -> com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Unbaked.CODEC);
        // the block entity renderer goes in a registry too, under the block entity's id
        event.register(net.minecraft.client.core.registries.ClientRegistries.BLOCK_ENTITY_RENDERER,
                MoreVanillaishEnchants.id("mob_head"),
                () -> (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<
                        com.morevanillaish.enchants.heads.MobHeadBlockEntity, com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.State>)
                        context -> new com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Block());
    }
    *///?}
}
