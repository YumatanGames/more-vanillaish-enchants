package com.morevanillaish.enchants.client;

import com.morevanillaish.enchants.Config;
import com.morevanillaish.enchants.DoubleJump;
import com.morevanillaish.enchants.ModEnchantments;
import com.morevanillaish.enchants.MoreVanillaishEnchants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Double Jump, client side: a fresh press of the jump key while in the air performs the next air jump
 * (the ground jump counts as the first). Landing, water, ladders and vines reset the count.
 */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID, value = Dist.CLIENT)
public final class DoubleJumpClient {
    private static boolean jumpWasDown;
    private static boolean onGroundAtTickStart;
    private static int jumpsDone = 1;
    private static long landedAt = Long.MIN_VALUE / 2;
    private static boolean usedAirJump;

    private DoubleJumpClient() {
    }

    /** Remember whether the player stood on the ground before this tick's movement (a press then is the ground jump). */
    @SubscribeEvent
    public static void onClientTickStart(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        onGroundAtTickStart = player != null && player.onGround();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            jumpWasDown = false;
            return;
        }
        boolean jumpDown = minecraft.options.keyJump.isDown();
        boolean pressedNow = jumpDown && !jumpWasDown;
        jumpWasDown = jumpDown;

        long now = player.level().getGameTime();
        if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) {
            if (usedAirJump) {
                landedAt = now; // the cooldown (config) starts when you land after double jumping
                usedAirJump = false;
            }
            jumpsDone = 1;
            return;
        }
        if (!pressedNow || onGroundAtTickStart || minecraft.screen != null || player.isPassenger() || player.getAbilities().flying
                || player.isFallFlying() || player.isSpectator()) {
            return;
        }
        int enchantLevel = ModEnchantments.level(player.level(), ModEnchantments.DOUBLE_JUMP,
                player.getItemBySlot(EquipmentSlot.FEET));
        if (jumpsDone >= DoubleJump.allowedJumps(enchantLevel) || ModEnchantments.wearsTooHeavyArmor(player)) {
            return;
        }
        if (now - landedAt < Config.DOUBLE_JUMP_COOLDOWN.get()) {
            return; // still cooling down since the last landing after a double jump
        }
        usedAirJump = true;
        jumpsDone++;

        Vec3 motion = player.getDeltaMovement();
        if (jumpsDone == 2) {
            double up = enchantLevel >= 2 ? DoubleJump.SECOND_JUMP_LEVEL_2 : DoubleJump.SECOND_JUMP;
            double push = 0.0;
            if (enchantLevel >= 2 && player.input.forwardImpulse > 0) {
                push = DoubleJump.FORWARD_PUSH_LEVEL_2;
            }
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            player.setDeltaMovement(motion.x - Mth.sin(yaw) * push, up, motion.z + Mth.cos(yaw) * push);
        } else {
            player.setDeltaMovement(motion.x, DoubleJump.THIRD_JUMP, motion.z);
        }
        PacketDistributor.sendToServer(new DoubleJump.Payload(jumpsDone));
    }
}
