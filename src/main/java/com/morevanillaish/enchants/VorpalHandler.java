package com.morevanillaish.enchants;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.morevanillaish.enchants.heads.MobHeadData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Vorpal (swords and axes, I-III): a CRITICAL melee killing blow has a 2% / 8% / 20% chance to drop the victim's head
 * (a kill by a normal hit never drops one). Crits come from Vorpal itself (5/10/25%), glowing targets, or jump attacks.
 * <ul>
 *   <li>Vorpal's roll comes on top of the mob's normal head drop (a wither skeleton keeps its vanilla 2.5% + 1% per
 *       Looting level), so Vorpal is never worse than vanilla and works together with Looting.</li>
 *   <li>A mob never drops more than one of its head, whatever dropped it.</li>
 * </ul>
 * Which mob drops which head is the config list vorpal.heads ("entity_id=item_id"); a killed player drops their own head.
 */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID)
public final class VorpalHandler {
    /** Entities that just took a critical melee hit: entity UUID -> game time of the hit. */
    private static final Map<UUID, Long> CRITICAL_HITS = new HashMap<>();

    private VorpalHandler() {
    }

    /** Remember that this entity just took a critical melee hit (a head only drops on a critical killing blow). */
    public static void markCriticalHit(Entity target) {
        if (target.level().isClientSide()) {
            return;
        }
        long now = target.level().getGameTime();
        if (CRITICAL_HITS.size() > 512) {
            CRITICAL_HITS.values().removeIf(time -> now - time > 20);
        }
        CRITICAL_HITS.put(target.getUUID(), now);
    }

    /** Runs after every other mod, so it sees whether the hit really ended up critical (jump attacks included). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit()) {
            markCriticalHit(event.getTarget());
        }
    }

    private static boolean killedByCriticalHit(LivingEntity victim) {
        Long time = CRITICAL_HITS.remove(victim.getUUID());
        return time != null && victim.level().getGameTime() - time <= 1;
    }

    private static double chance(int level) {
        return switch (level) {
            case 1 -> 0.02;
            case 2 -> 0.08;
            default -> level >= 3 ? 0.20 : 0.0;
        };
    }

    /** Runs late so heads added by vanilla loot tables and other mods are already in the list. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack head = headFor(victim);
        if (head.isEmpty()) {
            return; // this mob has no head item
        }
        Item headItem = head.getItem();

        int vorpalLevel = 0;
        // Melee kills only: the killer hit directly, with the weapon in their main hand.
        if (event.getSource().getEntity() instanceof LivingEntity killer && event.getSource().getDirectEntity() == killer) {
            vorpalLevel = ModEnchantments.level(level, ModEnchantments.VORPAL, killer.getMainHandItem());
        }

        // Vorpal's own roll, on top of the mob's normal head drop (e.g. the wither skeleton skull, with its Looting bonus).
        // Heads only come off with a critical killing blow (Vorpal's own crit chance, glowing targets or a jump attack).
        boolean critKill = killedByCriticalHit(victim);
        if (vorpalLevel > 0 && critKill && victim.getRandom().nextDouble() < chance(vorpalLevel)) {
            ItemEntity item = new ItemEntity(level, victim.getX(), victim.getY() + 0.5, victim.getZ(), head);
            item.setDefaultPickUpDelay();
            event.getDrops().add(item);
        }

        // Whatever dropped it: never more than one head.
        boolean kept = false;
        for (Iterator<ItemEntity> it = event.getDrops().iterator(); it.hasNext(); ) {
            ItemEntity drop = it.next();
            if (!drop.getItem().is(headItem)) {
                continue;
            }
            if (kept) {
                it.remove();
            } else {
                kept = true;
                if (drop.getItem().getCount() > 1) {
                    ItemStack one = drop.getItem().copy();
                    one.setCount(1);
                    drop.setItem(one);
                }
            }
        }
    }

    private static ItemStack headFor(LivingEntity victim) {
        if (victim instanceof Player player) {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(player.getGameProfile()));
            return head;
        }
        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        ItemStack listed = listedHead(entityId);
        if (!listed.isEmpty()) {
            return listed;
        }
        // Every other mob, vanilla or modded: a mob head drawn from the mob itself (keeps its variant).
        return Config.VORPAL_MOB_HEADS.get() ? MobHeadData.fromEntity(victim) : ItemStack.EMPTY;
    }

    /** A head item from the config list (vanilla heads by default), or empty. */
    private static ItemStack listedHead(String entityId) {
        for (String entry : Config.VORPAL_HEADS.get()) {
            int eq = entry.indexOf('=');
            if (eq <= 0 || !entry.substring(0, eq).trim().equals(entityId)) {
                continue;
            }
            ResourceLocation itemId = ResourceLocation.tryParse(entry.substring(eq + 1).trim());
            if (itemId == null) {
                return ItemStack.EMPTY;
            }
            Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
            return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        }
        return ItemStack.EMPTY;
    }
}
