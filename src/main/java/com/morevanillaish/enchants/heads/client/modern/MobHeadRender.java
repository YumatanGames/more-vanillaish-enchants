package com.morevanillaish.enchants.heads.client.modern;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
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
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.morevanillaish.enchants.heads.MobHeadData;
import com.morevanillaish.enchants.mixin.ModelPartAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * The 1.21.11+ version of heads/client/MobHeadRender: draws a mob head live from the mob's own model and texture.
 * The game now describes what to draw and draws it later, so the mob's renderer is asked to "submit" the mob into a
 * recorder; each recorded model (body and overlay layers) is then drawn with everything but its head hidden.
 */
public final class MobHeadRender {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Largest size (in model pixels, 16 = one block) a placed or worn head is drawn at; bigger heads are scaled down. */
    private static final float MAX_SIZE = 10.0F;
    /** Inventory icons, item frames and dropped items: like a vanilla skull, so nothing spills out of the slot. */
    private static final float MAX_SIZE_SMALL = 8.0F;
    private static final float TROPHY_SIZE = 0.5F;
    private static final float TROPHY_SIZE_SMALL = 0.4F;

    /** The head of a model: the chain of parts from the root down to it, and everything that belongs to the head. */
    private record HeadModel(List<ModelPart> chain, Set<ModelPart> headTree) {
        static final HeadModel NONE = new HeadModel(List.of(), Set.of());

        boolean found() {
            return !chain.isEmpty();
        }
    }

    /** One model the mob's renderer asked to draw. */
    private record Submitted(Model<Object> model, Object state, RenderType renderType, int color, int order) {
    }

    private static final int MAX_STAND_INS = 2048;
    private static final Map<String, Entity> ENTITIES = new LinkedHashMap<>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entity> eldest) {
            return size() > MAX_STAND_INS;
        }
    };
    private static final Map<Model<?>, HeadModel> HEAD_MODELS = new WeakHashMap<>();
    private static final Set<EntityType<?>> FAILED = new HashSet<>();
    private static final Set<EntityType<?>> TROPHIES = new HashSet<>();
    private static Level entitiesLevel;
    private static int nextStandInId = -1_000_000;

    private MobHeadRender() {
    }

    /** Same parameters as the 1.21.1 renderer: see there. */
    public static void render(CompoundTag data, float skullYRot, Direction wall, boolean small, PoseStack pose,
                              SubmitNodeCollector collector, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || data == null || data.isEmpty()) {
            return;
        }
        Entity entity = entityFor(data, minecraft.level);
        if (entity == null || FAILED.contains(entity.getType())) {
            return;
        }
        pose.pushPose();
        try {
            EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
            if (!renderHead(dispatcher, entity, skullYRot, wall, small, pose, collector, light)) {
                if (TROPHIES.add(entity.getType())) {
                    LOGGER.info("More Vanilla(ish) Enchants: {} has no head part in its model, drawing a trophy instead",
                            EntityType.getKey(entity.getType()));
                }
                renderTrophy(dispatcher, entity, skullYRot, wall, small, pose, collector, light);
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
            Entity entity = MobHeadData.standIn(data, level);
            if (entity != null) {
                entity.setId(nextStandInId--); // 26.3+ refuses to draw a mob without one; negative never clashes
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
    private static boolean renderHead(EntityRenderDispatcher dispatcher, Entity entity, float skullYRot, Direction wall,
                                      boolean small, PoseStack pose, SubmitNodeCollector collector, int light) {
        EntityRenderer renderer = dispatcher.getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer)) {
            return false;
        }
        EntityRenderState created = renderer.createRenderState(entity, 0.0F);
        if (!(created instanceof LivingEntityRenderState state)) {
            return false;
        }
        // Rest pose, adult proportions, looking straight ahead.
        state.walkAnimationPos = 0.0F;
        state.walkAnimationSpeed = 0.0F;
        state.ageInTicks = 0.0F;
        state.yRot = 0.0F;
        state.xRot = 0.0F;
        state.isBaby = false;
        state.ageScale = 1.0F;
        state.scale = 1.0F;
        state.nameTag = null;
        state.shadowPieces.clear();

        List<Submitted> submitted = new ArrayList<>();
        renderer.submit(state, new PoseStack(), recorder(submitted, 0), new CameraRenderState());
        if (submitted.isEmpty()) {
            return false;
        }
        Submitted body = submitted.get(0);
        HeadModel head = headModel(body.model());
        if (!head.found()) {
            return false;
        }
        body.model().setupAnim(body.state());

        // Where the head really is in the whole model: every parent's position, rotation and scale included.
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        Matrix4f matrix = new Matrix4f();
        List<ModelPart> chain = head.chain();
        for (int i = 0; i < chain.size() - 1; i++) {
            apply(matrix, chain.get(i));
        }
        addBounds(chain.get(chain.size() - 1), matrix, bounds);
        if (bounds[0] > bounds[3]) {
            return false;
        }
        float size = Math.max(bounds[3] - bounds[0], Math.max(bounds[4] - bounds[1], bounds[5] - bounds[2]));
        float maxSize = small ? MAX_SIZE_SMALL : MAX_SIZE;
        float scale = size > maxSize ? maxSize / size : 1.0F;
        float depthBlocks = (bounds[5] - bounds[2]) * scale / 16.0F;

        pose.pushPose();
        place(pose, 180.0F - skullYRot, wall, depthBlocks);
        pose.scale(scale, scale, scale);
        pose.scale(-1.0F, -1.0F, 1.0F); // model space: y points down, like every entity model
        // bottom of the head on the floor, centred
        pose.translate(-(bounds[0] + bounds[3]) / 32.0F, -bounds[4] / 16.0F, -(bounds[2] + bounds[5]) / 32.0F);
        for (Submitted part : submitted) {
            HeadModel partHead = headModel(part.model());
            if (!partHead.found()) {
                continue; // can't tell its head from its body: it would draw a whole body
            }
            collector.order(part.order()).submitCustomGeometry(pose, part.renderType(), (last, consumer) -> {
                part.model().setupAnim(part.state());
                Map<ModelPart, Boolean> hidden = new IdentityHashMap<>();
                for (ModelPart modelPart : part.model().allParts()) {
                    if (!partHead.headTree().contains(modelPart)) {
                        hidden.put(modelPart, modelPart.skipDraw);
                        modelPart.skipDraw = true;
                    }
                }
                try {
                    PoseStack local = new PoseStack();
                    local.last().set(last);
                    part.model().renderToBuffer(local, consumer, light, OverlayTexture.NO_OVERLAY, part.color());
                } finally {
                    hidden.forEach((modelPart, skip) -> modelPart.skipDraw = skip);
                }
            });
        }
        pose.popPose();
        return true;
    }

    /**
     * A collector that only writes down the models submitted to it. A proxy, because the list of things a collector can
     * be given differs between versions; methods are told apart by their parameter types, which survive remapping.
     */
    @SuppressWarnings("unchecked")
    private static SubmitNodeCollector recorder(List<Submitted> out, int order) {
        return (SubmitNodeCollector) Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(),
                new Class<?>[] {SubmitNodeCollector.class}, (self, method, args) -> {
                    Class<?>[] types = method.getParameterTypes();
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (types.length == 1 ? "equals" : method.getReturnType() == int.class ? "hash" : "text") {
                            case "equals" -> self == args[0];
                            case "hash" -> System.identityHashCode(self);
                            default -> "mob head recorder";
                        };
                    }
                    if (types.length == 1 && types[0] == int.class && method.getReturnType() == OrderedSubmitNodeCollector.class) {
                        return recorder(out, (Integer) args[0]);
                    }
                    if (types.length > 6 && types[0] == Model.class) {
                        if (method.isDefault()) {
                            return InvocationHandler.invokeDefault(self, method, args);
                        }
                        out.add(new Submitted((Model<Object>) args[0], args[1], (RenderType) args[3], (Integer) args[6], order));
                    }
                    return null; // items, name tags, shadows... are not part of a head
                });
    }

    /** Fallback: the whole mob, small, as a trophy figure (facing the same way a head would). */
    private static void renderTrophy(EntityRenderDispatcher dispatcher, Entity entity, float skullYRot, Direction wall,
                                     boolean small, PoseStack pose, SubmitNodeCollector collector, int light) {
        float scale = (small ? TROPHY_SIZE_SMALL : TROPHY_SIZE) / Math.max(0.1F, Math.max(entity.getBbWidth(), entity.getBbHeight()));
        pose.pushPose();
        place(pose, -skullYRot, wall, entity.getBbWidth() * scale);
        pose.scale(scale, scale, scale);
        EntityRenderState state = dispatcher.extractEntity(entity, 0.0F);
        state.lightCoords = light;
        state.shadowPieces.clear();
        dispatcher.submit(state, new CameraRenderState(), 0.0, 0.0, 0.0, pose, collector);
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
        for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) part).mve$cubes()) {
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
        for (ModelPart child : ((ModelPartAccessor) (Object) part).mve$children().values()) {
            addBounds(child, matrix, bounds);
        }
    }

    // ---- finding the head in a model ----

    private static HeadModel headModel(Model<?> model) {
        return HEAD_MODELS.computeIfAbsent(model, MobHeadRender::findHead);
    }

    /**
     * Breadth-first search for the head part. Best match wins: a part named exactly "head" (any case), then a name
     * containing "head" ("center_head", "Head2"...), then "skull"; between equally good names the shallower, then
     * shorter one.
     */
    private static HeadModel findHead(Model<?> model) {
        record Node(List<ModelPart> chain, String name) {
        }
        ArrayDeque<Node> queue = new ArrayDeque<>();
        queue.add(new Node(List.of(model.root()), ""));
        Node best = null;
        int bestScore = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            String lower = node.name().toLowerCase(Locale.ROOT);
            int match = lower.equals("head") ? 0 : lower.contains("head") ? 1 : lower.contains("skull") ? 2 : -1;
            if (match >= 0) {
                int score = match * 10000 + node.chain().size() * 100 + node.name().length();
                if (score < bestScore) {
                    best = node;
                    bestScore = score;
                }
            }
            ModelPart last = node.chain().get(node.chain().size() - 1);
            for (Map.Entry<String, ModelPart> child : ((ModelPartAccessor) (Object) last).mve$children().entrySet()) {
                List<ModelPart> chain = new ArrayList<>(node.chain());
                chain.add(child.getValue());
                queue.add(new Node(chain, child.getKey()));
            }
        }
        if (best == null) {
            return HeadModel.NONE;
        }
        Set<ModelPart> headTree = Collections.newSetFromMap(new IdentityHashMap<>());
        headTree.addAll(best.chain().get(best.chain().size() - 1).getAllParts());
        return new HeadModel(List.copyOf(best.chain()), headTree);
    }
}
