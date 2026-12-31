package com.morevanillaish.enchants.fabric.mixin;

import com.morevanillaish.enchants.CriticalHitHandler;
import com.morevanillaish.enchants.VorpalHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The "is this a critical hit" flag of a player's melee attack: Vorpal and glowing targets can switch it on. */
@Mixin(Player.class)
public abstract class PlayerCritMixin {
    @ModifyVariable(method = "attack", at = @At("STORE"), ordinal = 2)
    private boolean mve$rollCritical(boolean critical, Entity target) {
        Player player = (Player) (Object) this;
        boolean result = critical || CriticalHitHandler.rollPlayerCrit(player, target);
        if (result) {
            VorpalHandler.markCriticalHit(target);
        }
        return result;
    }
}
