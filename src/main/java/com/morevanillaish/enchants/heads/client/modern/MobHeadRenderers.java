package com.morevanillaish.enchants.heads.client.modern;

import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.morevanillaish.enchants.heads.MobHeadBlock;
import com.morevanillaish.enchants.heads.MobHeadBlockEntity;
import com.morevanillaish.enchants.heads.MobHeadData;
import com.morevanillaish.enchants.heads.MobWallHeadBlock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The 1.21.11+ placed-block renderer and item renderer, shared by both loaders. */
public final class MobHeadRenderers {
    private MobHeadRenderers() {
    }

    public static final class State extends BlockEntityRenderState {
        CompoundTag mob;
        BlockState block;
    }

    /** Placed heads: rotated like skulls (16 steps). */
    public static final class Block implements BlockEntityRenderer<MobHeadBlockEntity, State> {
        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(MobHeadBlockEntity head, State state, float partialTick, Vec3 camera,
                                       ModelFeatureRenderer.CrumblingOverlay breaking) {
            BlockEntityRenderer.super.extractRenderState(head, state, partialTick, camera, breaking);
            state.mob = head.mob();
            state.block = head.getBlockState();
        }

        @Override
        public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            BlockState block = state.block;
            if (block.getBlock() instanceof MobWallHeadBlock) {
                Direction facing = block.getValue(MobWallHeadBlock.FACING);
                MobHeadRender.render(state.mob, facing.toYRot(), facing, false, pose, collector, state.lightCoords);
            } else {
                float yRot = RotationSegment.convertToDegrees(block.getValue(MobHeadBlock.ROTATION));
                MobHeadRender.render(state.mob, yRot, null, false, pose, collector, state.lightCoords);
            }
        }
    }

    /** The item. "small" (inventory, item frame, dropped) is chosen by assets/.../items/mob_head.json. */
    public record Item(boolean small) implements SpecialModelRenderer<CompoundTag> {
        @Override
        public CompoundTag extractArgument(ItemStack stack) {
            return MobHeadData.data(stack);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            for (int i = 0; i < 8; i++) {
                output.accept(new Vector3f(i & 1, (i >> 1) & 1, (i >> 2) & 1));
            }
        }

        //? if <26.1 {
        @Override
        public void submit(CompoundTag data, net.minecraft.world.item.ItemDisplayContext context, PoseStack pose,
                           SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            MobHeadRender.render(data, 180.0F, null, small, pose, collector, light);
        }
        //?} else {
        /*@Override
        public void submit(CompoundTag data, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
                           boolean foil, int outline) {
            MobHeadRender.render(data, 180.0F, null, small, pose, collector, light);
        }
        *///?}
    }

    //? if <26.1 {
    public record Unbaked(boolean small) implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = Codec.BOOL.optionalFieldOf("small", false).xmap(Unbaked::new, Unbaked::small);

        @Override
        public SpecialModelRenderer<?> bake(SpecialModelRenderer.BakingContext context) {
            return new Item(small);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked> type() {
            return CODEC;
        }
    }
    //?} else {
    /*public record Unbaked(boolean small) implements SpecialModelRenderer.Unbaked<CompoundTag> {
        public static final MapCodec<Unbaked> CODEC = Codec.BOOL.optionalFieldOf("small", false).xmap(Unbaked::new, Unbaked::small);

        @Override
        public SpecialModelRenderer<CompoundTag> bake(SpecialModelRenderer.BakingContext context) {
            return new Item(small);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked<CompoundTag>> type() {
            return CODEC;
        }
    }
    *///?}
}
