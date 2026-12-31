package com.morevanillaish.enchants.fabric.mixin;

import com.morevanillaish.enchants.heads.MobHeadSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoteBlock.class)
public abstract class NoteBlockMixin {
    @Inject(method = "triggerEvent", at = @At("HEAD"), cancellable = true)
    private void mve$mobHeadSound(BlockState state, Level level, BlockPos pos, int id, int param,
                                  CallbackInfoReturnable<Boolean> cir) {
        if (MobHeadSounds.play(level, pos)) {
            cir.setReturnValue(false);
        }
    }
}
