package com.morevanillaish.enchants.heads.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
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
import net.minecraft.client.renderer.entity.layers.RenderLayer;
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
 * The mob's overlay layers (sheep wool, villager clothes and professions, collars, horse markings, glowing eyes...)
 * are drawn too, with everything except the head hidden. Mobs without a head part (slimes, GeckoLib mobs...) are drawn
 * as a small trophy of the whole mob instead. Heads stand on the block floor, centred, at most {@value #MAX_SIZE} pixels big.
 */
public final class MobHeadRender {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Largest size (in model pixels, 16 = one block) a head is drawn at; bigger heads are scaled down. */
    private static final float MAX_SIZE = 10.0F;
    private static final float TROPHY_SIZE = 0.5F;
    /** Layers that would draw items, armour or body-only decorations rather than the look of the head. */
    private static final List<String> SKIPPED_LAYERS = List.of("Item", "Armor", "Elytra", "Arrow", "Stinger",
            "StuckInBody", "Parrot", "Cape", "Deadmau5", "SpinAttack", "CustomHead", "Mushroom", "Flower", "Saddle",
            "Decor", "Carried", "Holds", "Held", "Leash", "Passenger");

    /** Head parts of a model, where the first one sits in the whole model, all its parts, and the head's parts. */
    private record HeadModel(List<ModelPart> parts, float pivotX, float pivotY, float pivotZ,
                             Set<ModelPart> headTree, List<ModelPart> allParts) {
        static final HeadModel NONE = new HeadModel(List.of(), 0, 0, 0, Set.of(), List.of());
    }

    /**
     * One stand-in mob per different head. Must be bigger than the number of different heads on screen: when stand-ins
     * get thrown away and recreated every frame, mobs that pick a random coat when created (many horses...) change
     * their look constantly, and it costs performance.
     */
    private static final int MAX_STAND_INS = 2048;
    private static final Map<String, Entity> ENTITIES = new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entity> eldest) {
            return size() > MAX_STAND_INS;
        }
    };
    private static final Map<EntityModel<?>, HeadModel> HEAD_MODELS = new WeakHashMap<>();
    private static final Map<RenderLayer<?, ?>, List<EntityModel<?>>> LAYER_MODELS = new WeakHashMap<>();
    private static final Set<EntityType<?>> FAILED = new HashSet<>();
    private static final Set<Class<?>> FAILED_LAYERS = new HashSet<>();
    private static final Set<EntityType<?>> TROPHIES = new HashSet<>();
    private static String lastReason = "";
    private static Level entitiesLevel;

    private static Field cubesField;
    private static Field childrenField;
    private static Field layersField;
    private static Method headPartsMethod;
    private static Method bodyPartsMethod;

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
            lastReason = renderer.getClass().getName() + ": not a living-entity renderer";
            boolean drawn = renderer instanceof LivingEntityRenderer<?, ?> living && entity instanceof LivingEntity mob
                    && renderHead(living, mob, pose, buffers, light);
            if (!drawn) {
                if (TROPHIES.add(entity.getType())) {
                    LOGGER.info("More Vanilla(ish) Enchants: {} has no head part in its model ({}), drawing a trophy instead",
                            EntityType.getKey(entity.getType()), lastReason);
                }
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
        HeadModel head = headModel(model);
        if (head.parts().isEmpty()) {
            lastReason = model.getClass().getName() + ": no head found";
            return false;
        }
        // Rest pose, adult proportions, looking straight ahead.
        model.young = false;
        model.attackTime = 0.0F;
        model.riding = false;
        model.prepareMobModel(entity, 0.0F, 0.0F, 0.0F);
        model.setupAnim(entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        ModelPart base = head.parts().get(0);
        float baseX = base.x;
        float baseY = base.y;
        float baseZ = base.z;
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (ModelPart part : head.parts()) {
            addBounds(part, part.x - baseX, part.y - baseY, part.z - baseZ, bounds);
        }
        if (bounds[0] > bounds[3]) {
            lastReason = model.getClass().getName() + ": head has no visible cubes";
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
        if (model instanceof AgeableListModel<?> || model instanceof HierarchicalModel<?>) {
            // Draw the head exactly like the game draws the whole mob (everything but the head hidden), so the overlay
            // layers below land on the very same surfaces - otherwise they flicker against each other from a distance.
            Map<ModelPart, Boolean> hidden = new IdentityHashMap<>();
            hideAllButHead(head, hidden);
            try {
                pose.pushPose();
                pose.translate(-head.pivotX() / 16.0F, -head.pivotY() / 16.0F, -head.pivotZ() / 16.0F);
                model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY, -1);
                pose.popPose();
            } finally {
                restore(hidden);
            }
            renderLayers(renderer, model, head, entity, pose, buffers, light);
        } else {
            // Unusual model types: draw the head parts directly (no overlay layers, they could not be lined up).
            for (ModelPart part : head.parts()) {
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
        }
        pose.popPose();
        return true;
    }

    /**
     * The mob's overlay layers, head only: every part outside the head is hidden (skipDraw, so the head below it still
     * draws) in the mob's model and in the layer's own models, and the pose is moved so the head lands where it was drawn.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void renderLayers(LivingEntityRenderer renderer, EntityModel model, HeadModel head, LivingEntity entity,
                                     PoseStack pose, MultiBufferSource buffers, int light) {
        List<RenderLayer> layers = layers(renderer);
        if (layers.isEmpty()) {
            return;
        }
        Map<ModelPart, Boolean> hiddenParent = new IdentityHashMap<>();
        hideAllButHead(head, hiddenParent);
        try {
            for (RenderLayer layer : layers) {
                if (skipLayer(layer)) {
                    continue;
                }
                Map<ModelPart, Boolean> hiddenLayer = new IdentityHashMap<>();
                pose.pushPose();
                try {
                    boolean usable = true;
                    for (EntityModel<?> layerModel : layerModels(layer)) {
                        if (layerModel == model) {
                            continue;
                        }
                        HeadModel layerHead = headModel(layerModel);
                        if (layerHead.parts().isEmpty()) {
                            usable = false; // can't tell its head from its body: it would draw a whole body
                            break;
                        }
                        hideAllButHead(layerHead, hiddenLayer);
                    }
                    if (usable) {
                        pose.translate(-head.pivotX() / 16.0F, -head.pivotY() / 16.0F, -head.pivotZ() / 16.0F);
                        layer.render(pose, buffers, light, entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
                    }
                } catch (Throwable error) {
                    FAILED_LAYERS.add(layer.getClass());
                    LOGGER.debug("More Vanilla(ish) Enchants: skipping head layer {}", layer.getClass().getName(), error);
                } finally {
                    pose.popPose();
                    restore(hiddenLayer);
                }
            }
        } finally {
            restore(hiddenParent);
        }
    }

    private static boolean skipLayer(RenderLayer<?, ?> layer) {
        if (FAILED_LAYERS.contains(layer.getClass())) {
            return true;
        }
        String name = layer.getClass().getSimpleName();
        for (String word : SKIPPED_LAYERS) {
            if (name.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static void hideAllButHead(HeadModel head, Map<ModelPart, Boolean> saved) {
        for (ModelPart part : head.allParts()) {
            if (!head.headTree().contains(part)) {
                saved.putIfAbsent(part, part.skipDraw);
                part.skipDraw = true;
            }
        }
    }

    private static void restore(Map<ModelPart, Boolean> saved) {
        saved.forEach((part, skip) -> part.skipDraw = skip);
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

    private static HeadModel headModel(EntityModel<?> model) {
        return HEAD_MODELS.computeIfAbsent(model, MobHeadRender::findHead);
    }

    @SuppressWarnings("unchecked")
    private static HeadModel findHead(EntityModel<?> model) {
        try {
            List<ModelPart> parts = new ArrayList<>();
            float[] pivot = new float[3];
            if (model instanceof AgeableListModel<?>) {
                for (ModelPart part : (Iterable<ModelPart>) headPartsMethod().invoke(model)) {
                    parts.add(part);
                }
                if (!parts.isEmpty()) {
                    pivot = new float[] {parts.get(0).x, parts.get(0).y, parts.get(0).z};
                }
            }
            if (parts.isEmpty() && model instanceof HierarchicalModel<?> hierarchical) {
                ModelPart found = findChild(hierarchical.root(), "head", pivot);
                if (found != null) {
                    parts.add(found);
                }
            }
            if (parts.isEmpty()) {
                ModelPart field = partField(model, "head");
                if (field != null) {
                    parts.add(field);
                    pivot = new float[] {field.x, field.y, field.z};
                }
            }
            if (parts.isEmpty()) {
                return HeadModel.NONE;
            }
            Set<ModelPart> headTree = Collections.newSetFromMap(new IdentityHashMap<>());
            for (ModelPart part : parts) {
                part.getAllParts().forEach(headTree::add);
            }
            return new HeadModel(List.copyOf(parts), pivot[0], pivot[1], pivot[2], headTree, allParts(model));
        } catch (ReflectiveOperationException | RuntimeException error) {
            return HeadModel.NONE;
        }
    }

    /** Every part of a model (for hiding everything but the head). */
    @SuppressWarnings("unchecked")
    private static List<ModelPart> allParts(EntityModel<?> model) throws ReflectiveOperationException {
        Set<ModelPart> all = Collections.newSetFromMap(new IdentityHashMap<>());
        if (model instanceof HierarchicalModel<?> hierarchical) {
            hierarchical.root().getAllParts().forEach(all::add);
        }
        if (model instanceof AgeableListModel<?>) {
            for (ModelPart part : (Iterable<ModelPart>) headPartsMethod().invoke(model)) {
                part.getAllParts().forEach(all::add);
            }
            for (ModelPart part : (Iterable<ModelPart>) bodyPartsMethod().invoke(model)) {
                part.getAllParts().forEach(all::add);
            }
        }
        for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getType() == ModelPart.class && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    ModelPart part = (ModelPart) field.get(model);
                    if (part != null) {
                        part.getAllParts().forEach(all::add);
                    }
                }
            }
        }
        return List.copyOf(all);
    }

    private static ModelPart partField(EntityModel<?> model, String name) throws IllegalAccessException {
        for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getType() == ModelPart.class && field.getName().equalsIgnoreCase(name)) {
                    field.setAccessible(true);
                    ModelPart part = (ModelPart) field.get(model);
                    if (part != null) {
                        return part;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Breadth-first search for the head part; {@code pivot} receives its position in the whole model. Best match wins:
     * a part named exactly "head" (any case), then a name containing "head" ("center_head", "Head2"...), then "skull";
     * between equally good names the shallower, then shorter one.
     */
    private static ModelPart findChild(ModelPart root, String name, float[] pivot) {
        record Node(ModelPart part, String name, int depth, float x, float y, float z) {
        }
        ArrayDeque<Node> queue = new ArrayDeque<>();
        queue.add(new Node(root, "", 0, root.x, root.y, root.z));
        Node best = null;
        int bestScore = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            int score = nameScore(node.name(), name);
            if (score < Integer.MAX_VALUE) {
                score = score * 10000 + node.depth() * 100 + node.name().length();
                if (score < bestScore) {
                    best = node;
                    bestScore = score;
                }
            }
            for (Map.Entry<String, ModelPart> child : children(node.part()).entrySet()) {
                ModelPart part = child.getValue();
                queue.add(new Node(part, child.getKey(), node.depth() + 1, node.x() + part.x, node.y() + part.y, node.z() + part.z));
            }
        }
        if (best == null) {
            return null;
        }
        pivot[0] = best.x();
        pivot[1] = best.y();
        pivot[2] = best.z();
        return best.part();
    }

    /** 0 = exactly the name, 1 = contains it, 2 = contains "skull", MAX = no match. */
    private static int nameScore(String partName, String wanted) {
        String lower = partName.toLowerCase(java.util.Locale.ROOT);
        if (lower.equals(wanted)) {
            return 0;
        }
        if (lower.contains(wanted)) {
            return 1;
        }
        if (lower.contains("skull")) {
            return 2;
        }
        return Integer.MAX_VALUE;
    }

    /** Models a layer draws with besides its parent's (e.g. the sheep's wool model). */
    private static List<EntityModel<?>> layerModels(RenderLayer<?, ?> layer) {
        return LAYER_MODELS.computeIfAbsent(layer, l -> {
            List<EntityModel<?>> found = new ArrayList<>();
            for (Class<?> c = l.getClass(); c != null && c != RenderLayer.class && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (EntityModel.class.isAssignableFrom(field.getType()) && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                        try {
                            field.setAccessible(true);
                            Object value = field.get(l);
                            if (value instanceof EntityModel<?> layerModel) {
                                found.add(layerModel);
                            }
                        } catch (ReflectiveOperationException | RuntimeException ignored) {
                            // not readable: ignore this field
                        }
                    }
                }
            }
            return List.copyOf(found);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<RenderLayer> layers(LivingEntityRenderer renderer) {
        try {
            if (layersField == null) {
                layersField = LivingEntityRenderer.class.getDeclaredField("layers");
                layersField.setAccessible(true);
            }
            return List.copyOf((List<RenderLayer>) layersField.get(renderer));
        } catch (ReflectiveOperationException | RuntimeException error) {
            return List.of();
        }
    }

    private static Method headPartsMethod() throws NoSuchMethodException {
        if (headPartsMethod == null) {
            headPartsMethod = AgeableListModel.class.getDeclaredMethod("headParts");
            headPartsMethod.setAccessible(true);
        }
        return headPartsMethod;
    }

    private static Method bodyPartsMethod() throws NoSuchMethodException {
        if (bodyPartsMethod == null) {
            bodyPartsMethod = AgeableListModel.class.getDeclaredMethod("bodyParts");
            bodyPartsMethod.setAccessible(true);
        }
        return bodyPartsMethod;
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
