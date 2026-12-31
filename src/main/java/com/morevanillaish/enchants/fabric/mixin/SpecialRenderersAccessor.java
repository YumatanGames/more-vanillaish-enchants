package com.morevanillaish.enchants.fabric.mixin;

//? if >=1.21.11 && <26.4 {
/*import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Where the game keeps its list of special item renderers (a registry from 26.4).
@Mixin(SpecialModelRenderers.class)
public interface SpecialRenderersAccessor {
    @Accessor("ID_MAPPER")
    static ExtraCodecs.LateBoundIdMapper<net.minecraft.resources.Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked>> mve$idMapper() {
        throw new AssertionError();
    }
}
*///?}
