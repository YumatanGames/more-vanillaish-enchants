package com.morevanillaish.enchants.heads;

import java.util.LinkedHashMap;
import java.util.Map;

import com.morevanillaish.enchants.mixin.LivingSoundInvoker;
import com.morevanillaish.enchants.mixin.MobSoundInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * Like vanilla mob heads, a Mob Head on top of a note block makes the note block play that mob's sound - for every
 * mob, modded ones included, because the mob itself is asked for its sound: ambient first (a cow moos), then its
 * hurt sound, then its death sound for mobs that are normally silent.
 * The block uses the CUSTOM_HEAD instrument (like the player head), so the note block switches to "head" mode; vanilla
 * only knows where to find the sound for skulls, so this handler plays it instead.
 */
public final class MobHeadSounds {
    private static final float VOLUME = 3.0F; // the volume vanilla note blocks play at
    private static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SoundEvent> eldest) {
            return size() > 64;
        }
    };

    private MobHeadSounds() {
    }

    /** Plays the sound of the mob head on top of this note block. True if there is one: vanilla must stay silent then. */
    public static boolean play(Level world, BlockPos pos) {
        if (!(world.getBlockEntity(pos.above()) instanceof MobHeadBlockEntity head)) {
            return false;
        }
        if (world instanceof ServerLevel level && !head.mob().isEmpty()) { // the server plays the sound for everyone
            SoundEvent sound = soundOf(head.mob(), level);
            if (sound != null) {
                level.playSound(null, pos, sound, SoundSource.RECORDS, VOLUME, 1.0F);
            }
        }
        return true;
    }

    private static SoundEvent soundOf(CompoundTag data, ServerLevel level) {
        String key = data.toString();
        if (SOUNDS.containsKey(key)) {
            return SOUNDS.get(key);
        }
        SoundEvent sound = null;
        try {
            Entity entity = MobHeadData.standIn(data, level);
            if (entity instanceof LivingEntity living) {
                if (living instanceof Mob) {
                    sound = ((MobSoundInvoker) living).mve$getAmbientSound();
                }
                if (sound == null) {
                    sound = ((LivingSoundInvoker) living).mve$getHurtSound(level.damageSources().generic());
                }
                if (sound == null) {
                    sound = ((LivingSoundInvoker) living).mve$getDeathSound();
                }
            }
        } catch (Throwable ignored) {
            sound = null; // a mob that can't be created off-world simply stays silent
        }
        SOUNDS.put(key, sound);
        return sound;
    }

}
