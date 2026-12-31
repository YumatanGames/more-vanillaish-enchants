package com.morevanillaish.enchants.neoforge;

import com.mojang.serialization.MapCodec;
import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.DoubleJump;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(MoreVanillaishEnchants.MOD_ID)
public final class NeoForgeMod {
    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MoreVanillaishEnchants.MOD_ID);

    static {
        CONDITIONS.register("enabled", () -> EnabledCondition.CODEC);
    }

    public NeoForgeMod(IEventBus modBus, ModContainer container) {
        // same file name on every version (the default changed with the type's name in 26.3)
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC, MoreVanillaishEnchants.MOD_ID + "-common.toml");
        CONDITIONS.register(modBus);
        NeoForgeHeads.register(modBus);
        //? if <1.21.11
        EnchanterBookModifier.register(modBus);
        modBus.addListener(NeoForgeMod::registerPayloads);
        modBus.addListener(NeoForgeMod::addPacks);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(DoubleJump.Payload.TYPE, DoubleJump.Payload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> DoubleJump.handleOnServer(payload, context.player())));
    }

    /** Adds the built-in "Hunter's Mark is incompatible with Mending" datapack when the config asks for it. */
    private static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA && Config.HUNTERS_MARK_EXCLUDES_MENDING.get()) {
            event.addPackFinders(MoreVanillaishEnchants.id("datapacks/hunters_mark_excludes_mending"), PackType.SERVER_DATA,
                    Component.literal("Hunter's Mark vs Mending"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }
}
