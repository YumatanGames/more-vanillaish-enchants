package com.morevanillaish.enchants.fabric.mixin;

import com.morevanillaish.enchants.CriticalHitHandler;
import com.morevanillaish.enchants.fabric.DeathDrops;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingDamageMixin {
    /** Critical arrows and critical hits by mobs. */
    //? if <1.21.11 {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float mve$criticalDamage(float amount, DamageSource source) {
    //?} else {
    /*@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float mve$criticalDamage(float amount, ServerLevel level, DamageSource source) {
    *///?}
        LivingEntity target = (LivingEntity) (Object) this;
        //? if <1.21.11 {
        boolean immune = target.isInvulnerableTo(source);
        //?} else {
        /*boolean immune = target.isInvulnerableTo(level, source);
        *///?}
        if (immune || target.isDeadOrDying() || target.invulnerableTime > 10) {
            return amount;
        }
        return CriticalHitHandler.modifyDamage(target, source, amount);
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void mve$holdDrops(ServerLevel level, DamageSource source, CallbackInfo ci) {
        DeathDrops.start();
    }

    @Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
    private void mve$releaseDrops(ServerLevel level, DamageSource source, CallbackInfo ci) {
        DeathDrops.finish((LivingEntity) (Object) this, level, source);
    }
}
