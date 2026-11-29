package com.morevanillaish.enchants.heads.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Draws a mob head live from the mob's own model and texture, so every mob (vanilla or modded) gets a head without
 * any textures in this mod. The head is found in the model as:
 * <ol>
 *   <li>the model's head parts (most vanilla "list" models: cows, chickens, zombies... including beaks, wattles, hats);</li>
 *   <li>a part named "head" (or containing "head"/"skull") anywhere in the model (newer vanilla and most modded models);</li>
 *   <li>a field named "head".</li>
 * </ol>
 * Its size and position are measured in the whole model with every rotation of the head and its parent parts included
 * (hoglins hold their head tilted down, an axolotl's head hangs off its body...), and it is drawn the way the game draws
 * the whole mob with everything but the head hidden, so overlay layers (sheep wool, villager clothes and professions,
 * glowing eyes...) line up exactly. Mobs without a head part (slimes, fish, squid...) become a small trophy of the whole mob.
 */
public final class MobHeadRender {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Largest size (in model pixels, 16 = one block) a placed or worn head is drawn at; bigger heads are scaled down. */
    private static final float MAX_SIZE = 10.0F;
    /** Inventory icons, item frames and dropped items: like a vanilla skull, so nothing spills out of the slot. */
    private static final float MAX_SIZE_SMALL = 8.0F;
    private static final float TROPHY_SIZE = 0.5F;
    private static final float TROPHY_SIZE_SMALL = 0.4F;
    /** Layers that would draw items, armour or body-only decorations rather than the look of the head. */
    private static final List<String> SKIPPED_LAYERS = List.of("Item", "Armor", "Elytra", "Arrow", "Stinger",
            "StuckInBody", "Parrot", "Cape", "Deadmau5", "SpinAttack", "CustomHead", "Mushroom", "Flower", "Saddle",
            "Decor", "Carried", "Holds", "Held", "Leash", "Passenger");

    /** The head of a model: for each head part the chain of parts from the model's top level down to it. */
    private record HeadModel(List<List<ModelPart>> chains, Set<ModelPart> headTree, List<ModelPart> allParts) {
        static final HeadModel NONE = new HeadModel(List.of(), Set.of(), List.of());

        boolean found() {
            return !chains.isEmpty();
        }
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
     * {@code wall}: the direction the head faces when hung on a wall (its back touches the wall), or null on the floor.
     * {@code small}: inventory icon, item frame or dropped item - kept within a skull's size.
     */
    public static void render(CompoundTag data, float skullYRot, Direction wall, boolean small, PoseStack pose,
                              MultiBufferSource buffers, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || data.isEmpty()) {
            return;
        }
        Entity entity = entityFor(data, minecraft.level);
        if (entity == null || FAILED.contains(entity.getType())) {
            return;
        }
        pose.pushPose();
        try {
            EntityRenderer<? super Entity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(entity);
            lastReason = renderer.getClass().getName() + ": not a living-entity renderer";
            boolean drawn = renderer instanceof LivingEntityRenderer<?, ?> living && entity instanceof LivingEntity mob
                    && renderHead(living, mob, skullYRot, wall, small, pose, buffers, light);
            if (!drawn) {
                if (TROPHIES.add(entity.getType())) {
                    LOGGER.info("More Vanilla(ish) Enchants: {} has no head part in its model ({}), drawing a trophy instead",
                            EntityType.getKey(entity.getType()), lastReason);
                }
                renderTrophy(minecraft.getEntityRenderDispatcher(), entity, skullYRot, wall, small, pose, buffers, light);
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

    /** Centre of the block (or against the wall), turned to face the right way. */
    private static void place(PoseStack pose, float yRotDegrees, Direction wall, float depthBlocks) {
        if (wall == null) {
            pose.translate(0.5F, 0.0F, 0.5F);
        } else {
            float back = 0.5F - depthBlocks / 2.0F; // the back of the head touches the wall
            pose.translate(0.5F - wall.getStepX() * back, 0.25F, 0.5F - wall.getStepZ() * back);
        }
        pose.mulPose(Axis.YP.rotationDegrees(yRotDegrees));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean renderHead(LivingEntityRenderer renderer, LivingEntity entity, float skullYRot, Direction wall,
                                      boolean small, PoseStack pose, MultiBufferSource buffers, int light) {
        EntityModel model = renderer.getModel();
        HeadModel head = headModel(model);
        if (!head.found()) {
            lastReason = model.getClass().getName() + ": no head found";
            return false;
        }
        // Rest pose, adult proportions, looking straight ahead.
        model.young = false;
        model.attackTime = 0.0F;
        model.riding = false;
        model.prepareMobModel(entity, 0.0F, 0.0F, 0.0F);
        model.setupAnim(entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        // Where the head really is in the whole model: every parent's position, rotation and scale included.
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (List<ModelPart> chain : head.chains()) {
            Matrix4f matrix = new Matrix4f();
            boolean visible = true;
            for (int i = 0; i < chain.size() - 1; i++) {
                visible &= chain.get(i).visible;
                apply(matrix, chain.get(i));
            }
            if (visible) {
                addBounds(chain.get(chain.size() - 1), matrix, bounds);
            }
        }
        if (bounds[0] > bounds[3]) {
            lastReason = model.getClass().getName() + ": head has no visible cubes";
            return false;
        }
        float size = Math.max(bounds[3] - bounds[0], Math.max(bounds[4] - bounds[1], bounds[5] - bounds[2]));
        float maxSize = small ? MAX_SIZE_SMALL : MAX_SIZE;
        float scale = size > maxSize ? maxSize / size : 1.0F;
        float depthBlocks = (bounds[5] - bounds[2]) * scale / 16.0F;

        ResourceLocation texture = renderer.getTextureLocation(entity);
        VertexConsumer consumer = buffers.getBuffer(model.renderType(texture));
        pose.pushPose();
        place(pose, 180.0F - skullYRot, wall, depthBlocks);
        pose.scale(scale, scale, scale);
        pose.scale(-1.0F, -1.0F, 1.0F); // model space: y points down, like every entity model
        // bottom of the head on the floor, centred
        pose.translate(-(bounds[0] + bounds[3]) / 32.0F, -bounds[4] / 16.0F, -(bounds[2] + bounds[5]) / 32.0F);
        if (model instanceof AgeableListModel<?> || model instanceof HierarchicalModel<?>) {
            // Draw the head exactly like the game draws the whole mob (everything but the head hidden), so the overlay
            // layers land on the very same surfaces - otherwise they flicker against each other from a distance.
            Map<ModelPart, Boolean> hidden = new IdentityHashMap<>();
            hideAllButHead(head, hidden);
            try {
                model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY, -1);
            } finally {
                restore(hidden);
            }
            renderLayers(renderer, model, head, entity, pose, buffers, light);
        } else {
            // Unusual model types: draw each head part through its parents (no overlay layers, they could not be lined up).
            for (List<ModelPart> chain : head.chains()) {
                pose.pushPose();
                for (int i = 0; i < chain.size() - 1; i++) {
                    chain.get(i).translateAndRotate(pose);
                }
                chain.get(chain.size() - 1).render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        pose.popPose();
        return true;
    }

    /**
     * The mob's overlay layers, head only: every part outside the head is hidden (skipDraw, so the head below it still
     * draws) in the mob's model and in the layer's own models.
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
                        if (!layerHead.found()) {
                            usable = false; // can't tell its head from its body: it would draw a whole body
                            break;
                        }
                        hideAllButHead(layerHead, hiddenLayer);
                    }
                    if (usable) {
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

    /** Fallback: the whole mob, small, as a trophy figure (facing the same way a head would). */
    private static void renderTrophy(EntityRenderDispatcher dispatcher, Entity entity, float skullYRot, Direction wall,
                                     boolean small, PoseStack pose, MultiBufferSource buffers, int light) {
        float scale = (small ? TROPHY_SIZE_SMALL : TROPHY_SIZE) / Math.max(0.1F, Math.max(entity.getBbWidth(), entity.getBbHeight()));
        pose.pushPose();
        place(pose, -skullYRot, wall, entity.getBbWidth() * scale);
        pose.scale(scale, scale, scale);
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 0.0F, pose, buffers, light);
        } finally {
            dispatcher.setRenderShadow(Minecraft.getInstance().options.entityShadows().get());
        }
        pose.popPose();
    }

    // ---- measuring ----

    /** Same transform ModelPart.translateAndRotate applies, in model pixels. */
    private static void apply(Matrix4f matrix, ModelPart part) {
        matrix.translate(part.x, part.y, part.z);
        if (part.xRot != 0.0F || part.yRot != 0.0F || part.zRot != 0.0F) {
            matrix.rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        }
        if (part.xScale != 1.0F || part.yScale != 1.0F || part.zScale != 1.0F) {
            matrix.scale(part.xScale, part.yScale, part.zScale);
        }
    }

    private static void addBounds(ModelPart part, Matrix4f parent, float[] bounds) {
        if (!part.visible) {
            return;
        }
        Matrix4f matrix = new Matrix4f(parent);
        apply(matrix, part);
        Vector3f corner = new Vector3f();
        for (ModelPart.Cube cube : cubes(part)) {
            for (int i = 0; i < 8; i++) {
                corner.set((i & 1) == 0 ? cube.minX : cube.maxX, (i & 2) == 0 ? cube.minY : cube.maxY, (i & 4) == 0 ? cube.minZ : cube.maxZ);
                matrix.transformPosition(corner);
                bounds[0] = Math.min(bounds[0], corner.x);
                bounds[1] = Math.min(bounds[1], corner.y);
                bounds[2] = Math.min(bounds[2], corner.z);
                bounds[3] = Math.max(bounds[3], corner.x);
                bounds[4] = Math.max(bounds[4], corner.y);
                bounds[5] = Math.max(bounds[5], corner.z);
            }
        }
        for (ModelPart child : children(part).values()) {
            addBounds(child, matrix, bounds);
        }
    }

    // ---- finding the head in a model ----

    private static HeadModel headModel(EntityModel<?> model) {
        return HEAD_MODELS.computeIfAbsent(model, MobHeadRender::findHead);
    }

    @SuppressWarnings("unchecked")
    private static HeadModel findHead(EntityModel<?> model) {
        try {
            List<ModelPart> tops = topParts(model);
            List<List<ModelPart>> chains = new ArrayList<>();
            if (model instanceof AgeableListModel<?>) {
                for (ModelPart part : (Iterable<ModelPart>) headPartsMethod().invoke(model)) {
                    chains.add(List.of(part));
                }
            }
            if (chains.isEmpty()) {
                List<ModelPart> chain = findNamed(tops, "head");
                if (chain != null) {
                    chains.add(chain);
                }
            }
            if (chains.isEmpty()) {
                ModelPart field = partField(model, "head");
                if (field != null) {
                    List<ModelPart> chain = pathTo(tops, field);
                    chains.add(chain != null ? chain : List.of(field));
                }
            }
            if (chains.isEmpty()) {
                return HeadModel.NONE;
            }
            Set<ModelPart> headTree = Collections.newSetFromMap(new IdentityHashMap<>());
            for (List<ModelPart> chain : chains) {
                chain.get(chain.size() - 1).getAllParts().forEach(headTree::add);
            }
            return new HeadModel(List.copyOf(chains), headTree, allParts(model, tops));
        } catch (ReflectiveOperationException | RuntimeException error) {
            return HeadModel.NONE;
        }
    }

    /** The model's top-level parts: what its renderToBuffer draws. */
    @SuppressWarnings("unchecked")
    private static List<ModelPart> topParts(EntityModel<?> model) throws ReflectiveOperationException {
        List<ModelPart> tops = new ArrayList<>();
        if (model instanceof HierarchicalModel<?> hierarchical) {
            tops.add(hierarchical.root());
        } else if (model instanceof AgeableListModel<?>) {
            for (ModelPart part : (Iterable<ModelPart>) headPartsMethod().invoke(model)) {
                tops.add(part);
            }
            for (ModelPart part : (Iterable<ModelPart>) bodyPartsMethod().invoke(model)) {
                tops.add(part);
            }
        } else {
            for (ModelPart part : partFields(model)) {
                tops.add(part);
            }
        }
        return tops;
    }

    /** Every part of a model (for hiding everything but the head). */
    private static List<ModelPart> allParts(EntityModel<?> model, List<ModelPart> tops) throws IllegalAccessException {
        Set<ModelPart> all = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ModelPart top : tops) {
            top.getAllParts().forEach(all::add);
        }
        for (ModelPart part : partFields(model)) {
            part.getAllParts().forEach(all::add);
        }
        return List.copyOf(all);
    }

    private static List<ModelPart> partFields(EntityModel<?> model) throws IllegalAccessException {
        List<ModelPart> parts = new ArrayList<>();
        for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getType() == ModelPart.class && !Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    ModelPart part = (ModelPart) field.get(model);
                    if (part != null) {
                        parts.add(part);
                    }
                }
            }
        }
        return parts;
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
     * Breadth-first search for the head part, returning the chain of parts from the top level down to it. Best match
     * wins: a part named exactly "head" (any case), then a name containing "head" ("center_head", "Head2"...), then
     * "skull"; between equally good names the shallower, then shorter one.
     */
    private static List<ModelPart> findNamed(List<ModelPart> tops, String name) {
        record Node(List<ModelPart> chain, String name) {
        }
        ArrayDeque<Node> queue = new ArrayDeque<>();
        for (ModelPart top : tops) {
            queue.add(new Node(List.of(top), ""));
        }
        Node best = null;
        int bestScore = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            int score = nameScore(node.name(), name);
            if (score < Integer.MAX_VALUE) {
                score = score * 10000 + node.chain().size() * 100 + node.name().length();
                if (score < bestScore) {
                    best = node;
                    bestScore = score;
                }
            }
            ModelPart last = node.chain().get(node.chain().size() - 1);
            for (Map.Entry<String, ModelPart> child : children(last).entrySet()) {
                List<ModelPart> chain = new ArrayList<>(node.chain());
                chain.add(child.getValue());
                queue.add(new Node(chain, child.getKey()));
            }
        }
        return best == null ? null : List.copyOf(best.chain());
    }

    /** 0 = exactly the name, 1 = contains it, 2 = contains "skull", MAX = no match. */
    private static int nameScore(String partName, String wanted) {
        String lower = partName.toLowerCase(Locale.ROOT);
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

    /** The chain of parts from a top-level part down to {@code target}, or null. */
    private static List<ModelPart> pathTo(List<ModelPart> tops, ModelPart target) {
        for (ModelPart top : tops) {
            List<ModelPart> path = new ArrayList<>();
            if (pathTo(top, target, path)) {
                return List.copyOf(path);
            }
        }
        return null;
    }

    private static boolean pathTo(ModelPart part, ModelPart target, List<ModelPart> path) {
        path.add(part);
        if (part == target) {
            return true;
        }
        for (ModelPart child : children(part).values()) {
            if (pathTo(child, target, path)) {
                return true;
            }
        }
        path.remove(path.size() - 1);
        return false;
    }

    /** Models a layer draws with besides its parent's (e.g. the sheep's wool model). */
    private static List<EntityModel<?>> layerModels(RenderLayer<?, ?> layer) {
        return LAYER_MODELS.computeIfAbsent(layer, l -> {
            List<EntityModel<?>> found = new ArrayList<>();
            for (Class<?> c = l.getClass(); c != null && c != RenderLayer.class && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (EntityModel.class.isAssignableFrom(field.getType()) && !Modifier.isStatic(field.getModifiers())) {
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
