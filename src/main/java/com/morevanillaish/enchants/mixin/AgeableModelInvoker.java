package com.morevanillaish.enchants.mixin;

import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AgeableListModel.class)
public interface AgeableModelInvoker {
    @Invoker("headParts")
    Iterable<ModelPart> mve$headParts();

    @Invoker("bodyParts")
    Iterable<ModelPart> mve$bodyParts();
}
