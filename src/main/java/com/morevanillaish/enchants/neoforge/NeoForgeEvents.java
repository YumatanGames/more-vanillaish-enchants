package com.morevanillaish.enchants.neoforge;

import com.morevanillaish.enchants.CriticalHitHandler;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import com.morevanillaish.enchants.ProspectorHandler;
import com.morevanillaish.enchants.VorpalHandler;
import com.morevanillaish.enchants.heads.MobHeadSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID)
public final class NeoForgeEvents {
    private NeoForgeEvents() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level && event.getPlayer() instanceof ServerPlayer player) {
            ProspectorHandler.onBreak(level, player, event.getPos(), event.getState(),
                    // let claim/protection mods cancel each extra ore like a normal break
                    (pos, state) -> !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled());
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        event.setAmount(CriticalHitHandler.modifyDamage(event.getEntity(), event.getSource(), event.getAmount()));
    }

    /** Player melee: Vorpal + glowing bonus turn a normal hit into a vanilla critical hit. */
    @SubscribeEvent
    public static void onPlayerCriticalHit(CriticalHitEvent event) {
        if (!event.isCriticalHit() && CriticalHitHandler.rollPlayerCrit(event.getEntity(), event.getTarget())) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(1.5F); // NeoForge leaves it at 1.0 for a hit that was not already critical
        }
    }

    /** Runs after every other mod, so it sees whether the hit really ended up critical (jump attacks included). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFinalCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit()) {
            VorpalHandler.markCriticalHit(event.getTarget());
        }
    }

    /** Runs late so heads added by vanilla loot tables and other mods are already in the list. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        VorpalHandler.onDrops(event.getEntity(), event.getSource(), event.getDrops());
    }

    @SubscribeEvent
    public static void onNoteBlockPlay(NoteBlockEvent.Play event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level && MobHeadSounds.play(level, event.getPos())) {
            event.setCanceled(true);
        }
    }
}
