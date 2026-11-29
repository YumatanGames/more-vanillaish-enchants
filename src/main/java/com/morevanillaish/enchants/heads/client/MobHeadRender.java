package com.morevanillaish.enchants.heads.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.morevanillaish.enchants.heads.MobHeadData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Draws a mob head live from the mob's own model and texture, so every mob (vanilla or modded) gets a head without
 * any textures in this mod. The head is found in the model as:
 * <ol>
 *   <li>the model's head parts (most vanilla "list" models: cows, chickens, zombies... including beaks, wattles, hats);</li>
 *   <li>a part named "head" anywhere in the model (newer vanilla and most modded models);</li>
 *   <li>a field named "head".</li>
 * </ol>
 * Mobs without a head part (slimes, GeckoLib mobs...) are drawn as a small trophy of the whole mob instead.
 * Drawn standing on the block floor, centred, at most {@value #MAX_SIZE} pixels big.
 */
public final class MobHeadRender {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Largest size (in model pixels, 16 = one block) a head is drawn at; bigger heads are scaled down. */
    private static final float MAX_SIZE = 10.0F;
    private static final float TROPHY_SIZE = 0.5F;

    private static final Map<String, Entity> ENTITIES = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entity> eldest) {
            return size() > 128;
        }
    };
    private static final Map<EntityModel<?>, List<ModelPart>> HEAD_PARTS = new WeakHashMap<>();
    private static final Set<EntityType<?>> FAILED = new HashSet<>();
    private static Level entitiesLevel;

    private static Field cubesField;
    private static Field childrenField;
    private static Method headPartsMethod;

    private MobHeadRender() {
    }

    /**
     * Draws the head of the mob described by {@code data}, with (0, 0, 0)-(1, 1, 1) being the block.
     * {@code skullYRot} works like a vanilla skull's rotation: 0 faces south, the item uses 180.
     */
    public static void render(CompoundTag data, float skullYRot, PoseStack pose, MultiBufferSource buffers, int light) {
        float yRotDegrees = 180.0F - skullYRot;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || data.isEmpty()) {
            return;
        }
        Entity entity = entityFor(data, minecraft.level);
        if (entity == null || FAILED.contains(entity.getType())) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(yRotDegrees));
        try {
            EntityRenderer<? super Entity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(entity);
            boolean drawn = renderer instanceof LivingEntityRenderer<?, ?> living && entity instanceof LivingEntity mob
                    && renderHead(living, mob, pose, buffers, light);
            if (!drawn) {
                renderTrophy(minecraft.getEntityRenderDispatcher(), entity, pose, buffers, light);
            }
        } catch (Throwable error) {
            FAILED.add(entity.getType());
            LOGGER.warn("More Vanilla(ish) Enchants: can't draw a head for {}, it will be invisible", EntityType.getKey(entity.getType()), error);
        }
        pose.popPose();
    }

    private static Entity entityFor(CompoundTag data, Level level) {
        if (level != entitiesLevel) {
            ENTITIES.clear();
            entitiesLevel = level;
        }
        String key = data.toString();
        Entity cached = ENTITIES.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Entity entity = EntityType.create(data, level).orElse(null);
            if (entity != null) {
                ENTITIES.put(key, entity);
            }
            return entity;
        } catch (Throwable error) {
            MobHeadData.type(data).ifPresent(FAILED::add);
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean renderHead(LivingEntityRenderer renderer, LivingEntity entity, PoseStack pose, MultiBufferSource buffers, int light) {
        EntityModel model = renderer.getModel();
        List<ModelPart> parts = headParts(model);
        if (parts.isEmpty()) {
            return false;
        }
        // Rest pose, looking straight ahead.
        model.young = entity.isBaby();
        model.attackTime = 0.0F;
        model.riding = false;
        model.prepareMobModel(entity, 0.0F, 0.0F, 0.0F);
        model.setupAnim(entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        ModelPart base = parts.get(0);
        float baseX = base.x;
        float baseY = base.y;
        float baseZ = base.z;
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (ModelPart part : parts) {
            addBounds(part, part.x - baseX, part.y - baseY, part.z - baseZ, bounds);
        }
        if (bounds[0] > bounds[3]) {
            return false; // nothing visible
        }
        float size = Math.max(bounds[3] - bounds[0], Math.max(bounds[4] - bounds[1], bounds[5] - bounds[2]));
        float scale = size > MAX_SIZE ? MAX_SIZE / size : 1.0F;

        ResourceLocation texture = renderer.getTextureLocation(entity);
        VertexConsumer consumer = buffers.getBuffer(model.renderType(texture));
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.scale(-1.0F, -1.0F, 1.0F); // model space: y points down, like every entity model
        pose.translate(-(bounds[0] + bounds[3]) / 32.0F, -bounds[4] / 16.0F, -(bounds[2] + bounds[5]) / 32.0F);
        for (ModelPart part : parts) {
            float x = part.x;
            float y = part.y;
            float z = part.z;
            part.x = x - baseX;
            part.y = y - baseY;
            part.z = z - baseZ;
            part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
            part.x = x;
            part.y = y;
            part.z = z;
        }
        pose.popPose();
        return true;
    }

    /** Fallback: the whole mob, small, as a trophy figure. */
    private static void renderTrophy(EntityRenderDispatcher dispatcher, Entity entity, PoseStack pose, MultiBufferSource buffers, int light) {
        float scale = TROPHY_SIZE / Math.max(0.1F, Math.max(entity.getBbWidth(), entity.getBbHeight()));
        pose.pushPose();
        pose.scale(scale, scale, scale);
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 0.0F, pose, buffers, light);
        } finally {
            dispatcher.setRenderShadow(Minecraft.getInstance().options.entityShadows().get());
        }
        pose.popPose();
    }

    // ---- finding the head in a model ----

    @SuppressWarnings("unchecked")
    private static List<ModelPart> headParts(EntityModel<?> model) {
        return HEAD_PARTS.computeIfAbsent(model, m -> {
            List<ModelPart> found = new ArrayList<>();
            try {
                if (m instanceof AgeableListModel<?>) {
                    if (headPartsMethod == null) {
                        headPartsMethod = AgeableListModel.class.getDeclaredMethod("headParts");
                        headPartsMethod.setAccessible(true);
                    }
                    for (ModelPart part : (Iterable<ModelPart>) headPartsMethod.invoke(m)) {
                        found.add(part);
                    }
                }
                if (found.isEmpty() && m instanceof HierarchicalModel<?> hierarchical) {
                    ModelPart head = findChild(hierarchical.root(), "head");
                    if (head != null) {
                        found.add(head);
                    }
                }
                if (found.isEmpty()) {
                    for (Class<?> c = m.getClass(); c != null && c != Object.class && found.isEmpty(); c = c.getSuperclass()) {
                        for (Field field : c.getDeclaredFields()) {
                            if (field.getType() == ModelPart.class && field.getName().equalsIgnoreCase("head")) {
                                field.setAccessible(true);
                                ModelPart part = (ModelPart) field.get(m);
                                if (part != null) {
                                    found.add(part);
                                    break;
                                }
                            }
                        }
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException error) {
                found.clear();
            }
            return Collections.unmodifiableList(found);
        });
    }

    /** Breadth-first search for a child part with this name. */
    private static ModelPart findChild(ModelPart root, String name) {
        ArrayDeque<ModelPart> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            ModelPart part = queue.poll();
            if (part.hasChild(name)) {
                return part.getChild(name);
            }
            queue.addAll(children(part).values());
        }
        return null;
    }

    private static void addBounds(ModelPart part, float offsetX, float offsetY, float offsetZ, float[] bounds) {
        if (!part.visible) {
            return;
        }
        for (ModelPart.Cube cube : cubes(part)) {
            bounds[0] = Math.min(bounds[0], offsetX + cube.minX);
            bounds[1] = Math.min(bounds[1], offsetY + cube.minY);
            bounds[2] = Math.min(bounds[2], offsetZ + cube.minZ);
            bounds[3] = Math.max(bounds[3], offsetX + cube.maxX);
            bounds[4] = Math.max(bounds[4], offsetY + cube.maxY);
            bounds[5] = Math.max(bounds[5], offsetZ + cube.maxZ);
        }
        for (ModelPart child : children(part).values()) {
            addBounds(child, offsetX + child.x, offsetY + child.y, offsetZ + child.z, bounds);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<ModelPart.Cube> cubes(ModelPart part) {
        try {
            if (cubesField == null) {
                cubesField = ModelPart.class.getDeclaredField("cubes");
                cubesField.setAccessible(true);
            }
            return (List<ModelPart.Cube>) cubesField.get(part);
        } catch (ReflectiveOperationException error) {
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, ModelPart> children(ModelPart part) {
        try {
            if (childrenField == null) {
                childrenField = ModelPart.class.getDeclaredField("children");
                childrenField.setAccessible(true);
            }
            return (Map<String, ModelPart>) childrenField.get(part);
        } catch (ReflectiveOperationException error) {
            return Map.of();
        }
    }
}
