package com.morevanillaish.enchants.fabric;

import com.morevanillaish.enchants.client.DoubleJumpClient;
import com.morevanillaish.enchants.heads.MobHeads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if <1.21.11
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class FabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> DoubleJumpClient.tickStart());
        ClientTickEvents.END_CLIENT_TICK.register(client -> DoubleJumpClient.tickEnd(ClientPlayNetworking::send));
        //? if <1.21.11 {
        BlockEntityRenderers.register(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(),
                context -> new com.morevanillaish.enchants.heads.client.MobHeadRenderers.Block());
        net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(MobHeads.MOB_HEAD_ITEM.get(),
                (stack, context, pose, buffers, light, overlay) ->
                        com.morevanillaish.enchants.heads.client.MobHeadRenderers.renderItem(stack, context, pose, buffers, light));
        //?}
        //? if >=1.21.11 && <26.4 {
        /*net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(MobHeads.MOB_HEAD_BLOCK_ENTITY.get(),
                context -> new com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Block());
        *///?}
        //? if >=26.4 {
        /*net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                com.morevanillaish.enchants.MoreVanillaishEnchants.id("mob_head"),
                (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<
                        com.morevanillaish.enchants.heads.MobHeadBlockEntity, com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.State>)
                        context -> new com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Block());
        *///?}
        //? if >=1.21.11 && <26.4 {
        /*com.morevanillaish.enchants.fabric.mixin.SpecialRenderersAccessor.mve$idMapper().put(
                com.morevanillaish.enchants.MoreVanillaishEnchants.id("mob_head"),
                com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Unbaked.CODEC);
        *///?}
        //? if >=26.4 {
        /*net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE,
                com.morevanillaish.enchants.MoreVanillaishEnchants.id("mob_head"),
                com.morevanillaish.enchants.heads.client.modern.MobHeadRenderers.Unbaked.CODEC);
        *///?}
    }
}
