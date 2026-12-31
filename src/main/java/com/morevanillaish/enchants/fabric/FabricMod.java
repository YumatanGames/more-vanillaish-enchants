package com.morevanillaish.enchants.fabric;

import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.DoubleJump;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.ProspectorHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class FabricMod implements ModInitializer {
    @Override
    public void onInitialize() {
        Config.ENABLE_VORPAL.get(); // loads every setting
        FabricConfig.save();
        ResourceConditions.register(EnabledResourceCondition.TYPE);
        FabricHeads.register();

        //? if <26.1 {
        PayloadTypeRegistry.playC2S().register(DoubleJump.Payload.TYPE, DoubleJump.Payload.STREAM_CODEC);
        //?} else {
        /*PayloadTypeRegistry.serverboundPlay().register(DoubleJump.Payload.TYPE, DoubleJump.Payload.STREAM_CODEC);
        *///?}
        ServerPlayNetworking.registerGlobalReceiver(DoubleJump.Payload.TYPE,
                (payload, context) -> DoubleJump.handleOnServer(payload, context.player()));

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer) {
                ProspectorHandler.onBreak(level, serverPlayer, pos, state,
                        // let claim/protection mods cancel each extra ore like a normal break
                        (next, ore) -> PlayerBlockBreakEvents.BEFORE.invoker()
                                .beforeBlockBreak(level, serverPlayer, next, ore, level.getBlockEntity(next)));
            }
        });

        if (Config.HUNTERS_MARK_EXCLUDES_MENDING.get()) {
            ResourceManagerHelper.registerBuiltinResourcePack(
                    MoreVanillaishEnchants.id("hunters_mark_excludes_mending"),
                    FabricLoader.getInstance().getModContainer(MoreVanillaishEnchants.MOD_ID).orElseThrow(),
                    Component.literal("Hunter's Mark vs Mending"), ResourcePackActivationType.ALWAYS_ENABLED);
        }
    }
}
