package com.morevanillaish.enchants.fabric;

import java.util.ArrayList;
import java.util.List;

import com.morevanillaish.enchants.VorpalHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;

/** Holds back a dying mob's item drops until Vorpal has looked at them (Fabric has no drops event). */
public final class DeathDrops {
    private static List<ItemEntity> drops;

    private DeathDrops() {
    }

    public static void start() {
        drops = new ArrayList<>();
    }

    public static boolean take(ItemEntity item) {
        return drops != null && drops.add(item);
    }

    public static void finish(LivingEntity victim, ServerLevel level, DamageSource source) {
        List<ItemEntity> held = drops;
        drops = null;
        if (held == null) {
            return;
        }
        VorpalHandler.onDrops(victim, source, held);
        held.forEach(level::addFreshEntity);
    }
}
