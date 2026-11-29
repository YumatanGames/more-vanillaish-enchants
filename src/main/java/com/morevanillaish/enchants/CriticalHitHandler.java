package com.morevanillaish.enchants;

import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Critical-hit chances. None of them add damage of their own: a critical hit is vanilla's x1.5 with vanilla's sound and
 * sparks. All chances add up into one roll per hit.
 * <ul>
 *   <li>Glowing targets: ANY attacker (players, archers, guards, mobs) gets +glowing_crit_bonus (config, default 4%).
 *       That makes Hunter's Mark I, which only applies the glow, useful for the whole group.</li>
 *   <li>Hunter's Mark (bows, crossbows): II = 5%, III = 15%; against a glowing target doubled at II (10%) and tripled
 *       at III (45%).</li>
 *   <li>Vorpal (swords and axes): I = 5%, II = 10%, III = 25%, whether the target glows or not (its head drops are in VorpalHandler).</li>
 * </ul>
 * Player melee goes through NeoForge's critical-hit event, so it is a real vanilla critical hit. Arrows and melee by
 * non-players have no such event, so the x1.5, the sparks and the sound are applied here.
 */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID)
public final class CriticalHitHandler {
    private static final float CRIT_MULTIPLIER = 1.5F;

    private CriticalHitHandler() {
    }

    private static boolean isGlowing(Entity target) {
        return target instanceof LivingEntity living && living.hasEffect(MobEffects.GLOWING);
    }

    private static double glowBonus(Entity target) {
        return isGlowing(target) ? Config.GLOWING_CRIT_BONUS.get() : 0.0;
    }

    /** Hunter's Mark's own chance: level II = 5% (10% vs glowing), level III = 15% (45% vs glowing). */
    private static double huntersMarkChance(int level, Entity target) {
        boolean glowing = isGlowing(target);
        if (level == 2) {
            return glowing ? 0.10 : 0.05;
        }
        if (level >= 3) {
            return glowing ? 0.45 : 0.15;
        }
        return 0.0;
    }

    /** Vorpal: 5% / 10% / 25%. */
    private static double vorpalCritChance(int level) {
        return switch (level) {
            case 1 -> 0.05;
            case 2 -> 0.10;
            default -> level >= 3 ? 0.25 : 0.0;
        };
    }

    /** Arrows (anyone's) and melee by non-players. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        Entity direct = event.getSource().getDirectEntity();
        Entity attacker = event.getSource().getEntity();
        double chance;
        if (direct instanceof AbstractArrow arrow) {
            ItemStack weapon = arrow.getWeaponItem();
            int markLevel = weapon == null ? 0 : ModEnchantments.level(level, ModEnchantments.HUNTERS_MARK, weapon);
            chance = huntersMarkChance(markLevel, target) + glowBonus(target);
        } else if (attacker instanceof LivingEntity living && !(attacker instanceof Player) && direct == attacker) {
            int vorpalLevel = ModEnchantments.level(level, ModEnchantments.VORPAL, living.getMainHandItem());
            chance = vorpalCritChance(vorpalLevel) + glowBonus(target);
        } else {
            return; // player melee is handled by onPlayerCriticalHit; everything else (fire, falls...) never crits
        }
        if (chance <= 0.0 || target.getRandom().nextDouble() >= chance) {
            return;
        }
        event.setAmount(event.getAmount() * CRIT_MULTIPLIER);
        if (!(direct instanceof AbstractArrow)) {
            VorpalHandler.markCriticalHit(target); // a critical melee blow can take the head (Vorpal)
        }
        level.getChunkSource().broadcastAndSend(target,
                new ClientboundAnimatePacket(target, ClientboundAnimatePacket.CRITICAL_HIT));
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Player melee: Vorpal + glowing bonus turn a normal hit into a vanilla critical hit. */
    @SubscribeEvent
    public static void onPlayerCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit()) {
            return; // already a crit (jump attack)
        }
        int vorpalLevel = ModEnchantments.level(event.getEntity().level(), ModEnchantments.VORPAL,
                event.getEntity().getMainHandItem());
        double chance = vorpalCritChance(vorpalLevel) + glowBonus(event.getTarget());
        if (chance > 0.0 && event.getEntity().getRandom().nextDouble() < chance) {
            event.setCriticalHit(true);
        }
    }
}
