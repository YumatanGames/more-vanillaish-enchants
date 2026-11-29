package com.morevanillaish.enchants.heads;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

import com.morevanillaish.enchants.MoreVanillaishEnchants;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

/**
 * Like vanilla mob heads, a Mob Head on top of a note block makes the note block play that mob's sound - for every
 * mob, modded ones included, because the mob itself is asked for its sound: ambient first (a cow moos), then its
 * hurt sound, then its death sound for mobs that are normally silent.
 * The block uses the CUSTOM_HEAD instrument (like the player head), so the note block switches to "head" mode; vanilla
 * only knows where to find the sound for skulls, so this handler plays it instead.
 */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID)
public final class MobHeadSounds {
    private static final float VOLUME = 3.0F; // the volume vanilla note blocks play at
    private static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SoundEvent> eldest) {
            return size() > 64;
        }
    };
    private static Method ambientSound;
    private static Method hurtSound;
    private static Method deathSound;

    private MobHeadSounds() {
    }

    @SubscribeEvent
    public static void onNoteBlockPlay(NoteBlockEvent.Play event) {
        BlockPos above = event.getPos().above();
        if (!(event.getLevel().getBlockEntity(above) instanceof MobHeadBlockEntity head)) {
            return;
        }
        event.setCanceled(true); // the vanilla "custom head" sound would be silent for this block
        if (!(event.getLevel() instanceof ServerLevel level) || head.mob().isEmpty()) {
            return; // the server plays the sound for everyone
        }
        SoundEvent sound = soundOf(head.mob(), level);
        if (sound != null) {
            level.playSound(null, event.getPos(), sound, SoundSource.RECORDS, VOLUME, 1.0F);
        }
    }

    private static SoundEvent soundOf(CompoundTag data, ServerLevel level) {
        String key = data.toString();
        if (SOUNDS.containsKey(key)) {
            return SOUNDS.get(key);
        }
        SoundEvent sound = null;
        try {
            Entity entity = EntityType.create(data, level).orElse(null);
            if (entity instanceof LivingEntity living) {
                if (living instanceof Mob) {
                    sound = invoke(ambientMethod(), living);
                }
                if (sound == null) {
                    sound = invoke(hurtMethod(), living, level.damageSources().generic());
                }
                if (sound == null) {
                    sound = invoke(deathMethod(), living);
                }
            }
        } catch (Throwable ignored) {
            sound = null; // a mob that can't be created off-world simply stays silent
        }
        SOUNDS.put(key, sound);
        return sound;
    }

    private static SoundEvent invoke(Method method, Object target, Object... args) {
        try {
            return (SoundEvent) method.invoke(target, args);
        } catch (ReflectiveOperationException | RuntimeException error) {
            return null;
        }
    }

    private static Method ambientMethod() throws NoSuchMethodException {
        if (ambientSound == null) {
            ambientSound = Mob.class.getDeclaredMethod("getAmbientSound");
            ambientSound.setAccessible(true);
        }
        return ambientSound;
    }

    private static Method hurtMethod() throws NoSuchMethodException {
        if (hurtSound == null) {
            hurtSound = LivingEntity.class.getDeclaredMethod("getHurtSound", DamageSource.class);
            hurtSound.setAccessible(true);
        }
        return hurtSound;
    }

    private static Method deathMethod() throws NoSuchMethodException {
        if (deathSound == null) {
            deathSound = LivingEntity.class.getDeclaredMethod("getDeathSound");
            deathSound.setAccessible(true);
        }
        return deathSound;
    }
}
