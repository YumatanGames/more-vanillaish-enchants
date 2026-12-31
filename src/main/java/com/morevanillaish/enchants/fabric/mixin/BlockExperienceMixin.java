package com.morevanillaish.enchants.fabric.mixin;

import com.morevanillaish.enchants.fabric.ExperienceCapture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class BlockExperienceMixin {
    @Inject(method = "popExperience", at = @At("HEAD"), cancellable = true)
    private void mve$collect(ServerLevel level, BlockPos pos, int amount, CallbackInfo ci) {
        if (ExperienceCapture.take(amount)) {
            ci.cancel();
        }
    }
}
