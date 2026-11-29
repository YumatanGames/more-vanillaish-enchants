package com.morevanillaish.enchants;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Double Jump, shared and server side. Player movement is decided by the client (see DoubleJumpClient), which
 * sends this message for every mid-air jump. The server checks the boots, makes the jump visible and audible to
 * others, and handles fall damage: the second jump does NOT cancel a long fall, but the small third jump
 * (level III) halves the fall distance built up so far.
 */
public final class DoubleJump {
    /** Vertical speed of the second jump (vanilla ground jump is 0.42). */
    public static final double SECOND_JUMP = 0.42;
    public static final double SECOND_JUMP_LEVEL_2 = 0.52;
    /** Extra forward push of the second jump from level II. */
    public static final double FORWARD_PUSH_LEVEL_2 = 0.15;
    /** The tiny third jump of level III. */
    public static final double THIRD_JUMP = 0.25;

    private DoubleJump() {
    }

    /** jumpNumber: 2 = second jump, 3 = third (tiny) jump. */
    public record Payload(int jumpNumber) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(MoreVanillaishEnchants.id("double_jump"));
        public static final StreamCodec<ByteBuf, Payload> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(Payload::new, Payload::jumpNumber);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Payload.TYPE, Payload.STREAM_CODEC, DoubleJump::handleOnServer);
    }

    /** How many jumps the boots allow in total (ground jump included): 1 = none extra, 2 or 3. */
    public static int allowedJumps(int enchantLevel) {
        if (enchantLevel <= 0) {
            return 1;
        }
        return enchantLevel >= 3 ? 3 : 2;
    }

    private static void handleOnServer(Payload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            int enchantLevel = ModEnchantments.level(player.level(), ModEnchantments.DOUBLE_JUMP,
                    player.getItemBySlot(EquipmentSlot.FEET));
            int jump = payload.jumpNumber();
            if (jump < 2 || jump > allowedJumps(enchantLevel) || ModEnchantments.wearsTooHeavyArmor(player)) {
                return;
            }
            if (jump == 3) {
                player.fallDistance *= 0.5F;
            }
            player.causeFoodExhaustion(jump == 3 ? 0.05F : 0.1F);
            int wear = Config.DOUBLE_JUMP_DURABILITY.get();
            if (wear > 0 && !player.getAbilities().instabuild) {
                player.getItemBySlot(EquipmentSlot.FEET).hurtAndBreak(wear, player, EquipmentSlot.FEET); // Unbreaking applies
            }
            player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(),
                    jump == 3 ? 3 : 6, 0.25, 0.0, 0.25, 0.02);
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.6F, jump == 3 ? 1.6F : 1.2F);
        });
    }
}
