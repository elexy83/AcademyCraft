package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.mixin.client.AnimalModelAccessor;
import cn.academy.mixin.client.ModelPartAccessor;
import cn.lambdalib2.util.GameTimer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.AnimalModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.ModelWithHead;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The star of Mental Out in the eyes of a mind (client only, MindStars), laid on the face of the entity's own model:
 * it turns with the head, as in the approved clips (tools/mentalout/redesign2.py, stars_on). One star on each eye, a
 * hair in front of the face (and of the hat layer), turned 6° outward; full bright and blended, it writes the depth:
 * the head hides it from behind.
 * <p>
 * The stars of the world are drawn at its end (flush, from ExteriorNegative), after Exterior's negative: as in the
 * approved clips, the signs keep their tones over the turned world. The ones drawn elsewhere (the player in the
 * inventory) are drawn at once.
 * <p>
 * The face is the first box of the model's head (ModelWithHead, AnimalModel's head parts, or the part named "head").
 * The eyes are where the game's textures have them: on the fifth row of an 8 px head (zombie, skeleton, player), on the
 * seventh of a 10 px one (villagers, illagers, witch), and for the animals of Mind Leash and Affection Implant in a
 * small table; elsewhere at 42 % of the face's height.
 */
public class MindStarFeature<T extends LivingEntity, M extends EntityModel<T>> extends FeatureRenderer<T, M> {

    public static final RenderLayer LAYER = RenderLayer.of("academy_mind_star", VertexFormats.POSITION_COLOR,
            VertexFormat.DrawMode.QUADS, 4096, false, true, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.LIGHTNING_PROGRAM)
                    .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                    .writeMaskState(RenderPhase.ALL_MASK)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .build(false));

    /** In front of the face, and of the hat layer (0.5 px): px. */
    private static final float FRONT = 0.55f;
    /** The star's half-height on an 8 px head (0.075 block, the clips' zombie). */
    private static final float STAR = 1.2f;

    /** Where the eyes are (px): the row of their centre from the top of the face, their distance from its middle
     * (edge: as far as the star fits, the eyes of the pig, the cow, the sheep and the chicken), the star's
     * half-height. */
    record Spot(float row, float dx, boolean edge, float h) {}

    private static final Map<EntityType<?>, Spot> SPOTS = new HashMap<>();

    static {
        SPOTS.put(EntityType.PIG, new Spot(3.5f, 0, true, STAR));
        SPOTS.put(EntityType.COW, new Spot(3.5f, 0, true, STAR));
        SPOTS.put(EntityType.MOOSHROOM, new Spot(3.5f, 0, true, STAR));
        SPOTS.put(EntityType.SHEEP, new Spot(2.5f, 0, true, 1.0f));
        SPOTS.put(EntityType.CHICKEN, new Spot(1.5f, 0, true, 0.7f));
        SPOTS.put(EntityType.WOLF, new Spot(2.5f, 1.5f, false, 0.8f)); // the clips' wolf (h 0.05 block)
        SPOTS.put(EntityType.CREEPER, new Spot(3f, 2f, false, STAR));
        SPOTS.put(EntityType.CAT, new Spot(1.5f, 1f, false, 0.6f));
        SPOTS.put(EntityType.OCELOT, new Spot(1.5f, 1f, false, 0.6f));
    }

    /**
     * How the parts of a model are read: in the game, by the accessor mixins; tools/offline/draw/Mental.java (without
     * the mixins) gives its own.
     */
    public interface Reader {
        List<ModelPart.Cuboid> cuboids(ModelPart part);

        Map<String, ModelPart> children(ModelPart part);

        Iterable<ModelPart> headParts(AnimalModel<?> model);

        /** AnimalModel's head of the young: { 1 if scaled else 0, its y offset, its z offset, its inverted scale }. */
        float[] childHead(AnimalModel<?> model);
    }

    public static Reader reader = new Reader() {
        @Override
        public List<ModelPart.Cuboid> cuboids(ModelPart part) {
            return ((ModelPartAccessor) (Object) part).ac$cuboids();
        }

        @Override
        public Map<String, ModelPart> children(ModelPart part) {
            return ((ModelPartAccessor) (Object) part).ac$children();
        }

        @Override
        public Iterable<ModelPart> headParts(AnimalModel<?> model) {
            return ((AnimalModelAccessor) model).ac$headParts();
        }

        @Override
        public float[] childHead(AnimalModel<?> model) {
            AnimalModelAccessor a = (AnimalModelAccessor) model;
            return new float[] { a.ac$headScaled() ? 1 : 0, a.ac$childHeadYOffset(), a.ac$childHeadZOffset(),
                    a.ac$invertedChildHeadScale() };
        }
    };

    /** The stars of the world being drawn, kept for its end (flush). */
    private static final VertexConsumerProvider.Immediate DEFERRED =
            VertexConsumerProvider.immediate(new BufferAllocator(LAYER.getExpectedBufferSize()));
    /** Between WorldRenderEvents.START and the world's end. */
    private static boolean inWorld;

    /** The world starts being drawn (WorldRenderEvents.START). */
    static void worldStarts() {
        inWorld = true;
    }

    /**
     * The world's end (WorldRenderEvents.END, after Exterior's negative): its stars, in the world's view, with the
     * terrain's fog (WorldRenderer#render has put both away by then).
     */
    static void flush(WorldRenderContext ctx) {
        inWorld = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.mul(ctx.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        Camera cam = ctx.camera();
        if (mc.world != null) {
            Vec3d p = cam.getPos();
            boolean thick = mc.world.getDimensionEffects().useThickFog(MathHelper.floor(p.x), MathHelper.floor(p.y)) ||
                    mc.inGameHud.getBossBarHud().shouldThickenFog();
            BackgroundRenderer.applyFog(cam, BackgroundRenderer.FogType.FOG_TERRAIN,
                    Math.max(ctx.gameRenderer().getViewDistance(), 32f), thick, ctx.tickCounter().getTickDelta(false));
        }
        DEFERRED.draw();
        BackgroundRenderer.clearFog();
        mv.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    public MindStarFeature(FeatureRendererContext<T, M> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, T e, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        MindStars.Star star = MindStars.get(e);
        if (star == null || e.isInvisible()) {
            return;
        }
        double[] st = star.at(GameTimer.getTime());
        if (st == null || st[1] <= 0.002) {
            return;
        }
        ms.push();
        ModelPart.Cuboid face = face(getContextModel(), ms);
        if (face != null) {
            draw(ms.peek(), (inWorld ? DEFERRED : vcp).getBuffer(LAYER), e.getType(), face, st, star.tone());
        }
        ms.pop();
    }

    /**
     * Applies to ms the transforms of the model's head (after setAngles: the head as it is drawn) and gives its face,
     * the head's own first box (the wolf's head holds it in its child, "real_head"); null if the model has no head.
     */
    public static ModelPart.Cuboid face(EntityModel<?> model, MatrixStack ms) {
        ModelPart head = null;
        if (model instanceof AnimalModel<?> am) {
            for (ModelPart p : reader.headParts(am)) {
                head = p;
                break;
            }
            if (head != null && am.child) { // AnimalModel#render: the head of the young
                float[] c = reader.childHead(am);
                if (c[0] != 0) {
                    float f = 1.5f / c[3];
                    ms.scale(f, f, f);
                }
                ms.translate(0, c[1] / 16f, c[2] / 16f);
            }
        } else if (model instanceof SinglePartEntityModel<?> sp) {
            // the head within the model's tree: the transforms of the parts above it first
            ModelPart target = model instanceof ModelWithHead mh ? mh.getHead() : null;
            List<ModelPart> path = new ArrayList<>();
            if (target != null ? pathTo(sp.getPart(), target, path) : pathTo(sp.getPart(), "head", path)) {
                for (int i = 0; i < path.size() - 1; ++i) {
                    path.get(i).rotate(ms);
                }
                head = path.get(path.size() - 1);
            }
        } else if (model instanceof ModelWithHead mh) {
            head = mh.getHead();
        }
        if (head == null || !head.visible || head.hidden) {
            return null;
        }
        head.rotate(ms);
        if (!reader.cuboids(head).isEmpty()) {
            return reader.cuboids(head).get(0);
        }
        for (ModelPart child : reader.children(head).values()) {
            List<ModelPart.Cuboid> c = reader.cuboids(child);
            if (!c.isEmpty() && child.visible) {
                child.rotate(ms);
                return c.get(0);
            }
        }
        return null;
    }

    /** The parts from part down to target (inclusive). */
    private static boolean pathTo(ModelPart part, ModelPart target, List<ModelPart> path) {
        path.add(part);
        if (part == target) {
            return true;
        }
        for (ModelPart child : reader.children(part).values()) {
            if (pathTo(child, target, path)) {
                return true;
            }
        }
        path.remove(path.size() - 1);
        return false;
    }

    /** The parts from part down to the one named name (inclusive). */
    private static boolean pathTo(ModelPart part, String name, List<ModelPart> path) {
        path.add(part);
        Map<String, ModelPart> children = reader.children(part);
        ModelPart direct = children.get(name);
        if (direct != null) {
            path.add(direct);
            return true;
        }
        for (ModelPart child : children.values()) {
            if (pathTo(child, name, path)) {
                return true;
            }
        }
        path.remove(path.size() - 1);
        return false;
    }

    /** { distance of the eyes from the middle of the face, row of their centre from its top, star half-height } (px). */
    static float[] eyes(EntityType<?> type, ModelPart.Cuboid c) {
        float w = c.maxX - c.minX, hh = c.maxY - c.minY;
        float row, dx, h;
        Spot spot = SPOTS.get(type);
        boolean edge = false;
        if (spot != null) {
            row = spot.row();
            dx = spot.dx();
            edge = spot.edge();
            h = spot.h();
        } else if (Math.abs(hh - 8) < 0.6f && w >= 7.5f) { // zombie, skeleton, player, enderman...
            row = 4.5f;
            dx = 2;
            h = STAR;
        } else if (Math.abs(hh - 10) < 0.6f && Math.abs(w - 8) < 0.6f) { // villagers, illagers, witch
            row = 6.5f;
            dx = 2;
            h = STAR;
        } else {
            row = 0.42f * hh;
            dx = 0.25f * w;
            h = Math.max(0.5f, Math.min(1.6f, 0.15f * w));
        }
        float fit = w / 2 - 0.84f * h; // the star within the face
        if (edge) {
            dx = fit;
        }
        dx = Math.max(0.3f, Math.min(dx, Math.max(0.3f, fit)));
        return new float[] { dx, row, h };
    }

    /** The two stars on the face (model space: the face looks to -z, its up is -y, the mob's right is -x). */
    public static void draw(MatrixStack.Entry en, VertexConsumer vc, EntityType<?> type, ModelPart.Cuboid c, double[] st,
                            int tone) {
        float[] eye = eyes(type, c);
        float cx = (c.minX + c.maxX) / 2, cy = c.minY + eye[1], z = c.minZ - FRONT;
        double h = eye[2] * st[0], alpha = st[1], parted = st[3] * 16, spin = st.length > 4 ? st[4] : 0;
        float[] col = MindStars.tones(tone, st[2]);
        for (int s = 1; s >= -1; s -= 2) {
            // s = 1: the mob's right eye (-x), turned 6° (redesign2.stars_on); a frozen mind's turns on, the two eyes
            // mirrored (§ 11.8)
            float ex = cx - s * eye[0];
            double rot = s * (Math.toRadians(6) + spin);
            if (parted <= 0) {
                double[] pts = MindStars.outline(h, rot, 0.14, 8);
                int n = pts.length / 2;
                for (int i = 0; i < n; ++i) {
                    int j = (i + 1) % n;
                    double xa = pts[2 * i], ya = pts[2 * i + 1], xb = pts[2 * j], yb = pts[2 * j + 1];
                    vertex(vc, en, ex, cy, z, 0, 0, col, 0, alpha);
                    vertex(vc, en, ex, cy, z, xa, ya, col, MindStars.shade(xa, ya, h), alpha);
                    vertex(vc, en, ex, cy, z, xb, yb, col, MindStars.shade(xb, yb, h), alpha);
                    vertex(vc, en, ex, cy, z, xb, yb, col, MindStars.shade(xb, yb, h), alpha);
                }
                continue;
            }
            // broken: its four points apart, each a thin spike
            for (int k = 0; k < 4; ++k) {
                double ang = rot + k * Math.PI / 2 + Math.PI / 2;
                double dxs = Math.cos(ang), dys = Math.sin(ang), sx = -Math.sin(ang), sy = Math.cos(ang);
                double bx = dxs * parted, by = dys * parted;
                double len = h * (k % 2 == 0 ? 1.0 : 0.84), w = h * 0.16;
                vertex(vc, en, ex, cy, z, bx - sx * w, by - sy * w, col, 0, alpha);
                vertex(vc, en, ex, cy, z, bx + dxs * len, by + dys * len, col, 0, alpha * 0.9);
                vertex(vc, en, ex, cy, z, bx + sx * w, by + sy * w, col, 1, alpha);
                vertex(vc, en, ex, cy, z, bx + sx * w, by + sy * w, col, 1, alpha);
            }
        }
    }

    /** A point of a star at (x, y) of its plane (x to the mob's right, y up), in px. */
    private static void vertex(VertexConsumer vc, MatrixStack.Entry en, float ex, float ey, float z, double x, double y,
                               float[] col, double shade, double alpha) {
        float k = (float) shade;
        vc.vertex(en, (float) (ex - x) / 16f, (float) (ey - y) / 16f, z / 16f)
                .color(col[0] + (col[3] - col[0]) * k, col[1] + (col[4] - col[1]) * k, col[2] + (col[5] - col[2]) * k,
                        (float) alpha);
    }

}
