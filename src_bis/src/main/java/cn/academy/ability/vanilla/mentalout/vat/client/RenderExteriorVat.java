package cn.academy.ability.vanilla.mentalout.vat.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the vat of Exterior (client only, 5x5x8, see MENTAL_OUT.md): the model made with Blender, look B "the twins" chosen by
 * the user on 2026-12-22 after the guide of the machines (MACHINE_DESIGN.md, family B: the vats of Academy City) and the anime
 * (Railgun T, E10 to E12: the brain of Shokuhou Misaki grown big, cut in two, each half in a column of glowing amber liquid,
 * held by threads of light); models/entity/exterior_vat.bin, tools/mentalout/exterior.py, its shading baked in
 * textures/entities/exterior_vat.png. A round black base, machined, with screwed panels, vents, two white covers and its name
 * plate; on it two columns of glass, each on a pad with a steel flange, their liquid lit from below by a ring; in each a half of
 * the brain (tools/mentalout/brain.py: its lobes, its cerebellum, its folds baked from a finer one) as if the brain had just been
 * cut in two (asked by the user): its front toward the front of the vat, its cut side toward the other half, the left half
 * (+x) in the left column of the vat; two dark caps with crowns, joined by a bridge on a spine at the back, where pipes and
 * cables go up; under each cap a glowing dome, the threads hang from it down into the brain; in front an indigo screen on an
 * arm, where a bar shows the development of the brain, then the charge. Its wear is the one chosen for the Matter Fabricator (a thin line inside the glass
 * where the liquid rests, short streaks of dried liquid under the pads, dried liquid around bolts). What is written on it is
 * in textures/entities/exterior_vat_decals.png (tools/mentalout/exterior_decals.py). A thin line of light around the base and
 * the caps tells its state (TOARU_STYLE.md): red without energy, yellow growing or charging, blue ready. As before, the brain
 * grows with its development, breathes, rises and falls, sways; bubbles rise; the liquid is brighter as it charges. The vat
 * drawn by code is kept aside in RenderExteriorVatV1.
 */
public final class RenderExteriorVat implements BlockEntityRenderer<TileExteriorVat> {

    static final Identifier TEXTURE = Resources.getTexture("entities/exterior_vat"),
            DECALS = Resources.getTexture("entities/exterior_vat_decals"), BUBBLE = Resources.getTexture("effects/mo_particle");
    /** White: the lights, the glass, the liquid and the threads take their color from their vertices. */
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    private static final RenderLayer BODY = RenderLayer.of("academy_exterior_vat", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 20, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    /**
     * What is written on it and its wear: over what is under it, without hiding anything. MARKS after the glass (outside it),
     * INNER before the glass (inside it, seen through it: the glass hides what is drawn after it).
     */
    private static final RenderLayer MARKS = marks("academy_exterior_vat_decals"), INNER = marks("academy_exterior_vat_residue");

    private static RenderLayer marks(String name) {
        return RenderLayer.of(name, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1 << 12, true, true,
                RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.ENTITY_TRANSLUCENT_PROGRAM)
                        .texture(new RenderPhase.Texture(DECALS, true, true))
                        .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .cull(RenderPhase.DISABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                        .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                        .writeMaskState(RenderPhase.COLOR_MASK)
                        .build(true));
    }

    // The materials of the model (MATERIALS in exterior.py): the baked ones first (the brain last of them); then its lights, its
    // glass, its liquid, what is written on it, what is on the inside of its glass
    private static final int BRAIN = 5, BAKED = 6, LIGHT = 6, EMIT = 7, CYAN = 8, STATE = 9, SCREEN = 10, TRACK = 11, THREAD = 12,
            GLASS = 13, LIQUID = 14, DECAL = 15, RESIDUE = 16, MATERIALS = 17;
    private static final float[][] WHITE = new float[MATERIALS][], LIT = new float[MATERIALS][3];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
        color(LIGHT, 1, 1, 0.86f, 0.62f);
        color(EMIT, 1, 1, 0.94f, 0.76f);
        color(CYAN, 1, 0.45f, 0.88f, 1);
        color(SCREEN, 1, 0.07f, 0.08f, 0.22f);
        color(TRACK, 1, 0.10f, 0.17f, 0.36f);
        color(THREAD, 1, 1, 0.84f, 0.40f);
    }

    /** Its state: without energy, growing or charging, ready (the line: red, yellow, blue). */
    public static final int NONE = 0, GROWING = 1, READY = 2;
    private static final float[] RED = { 1, 0.24f, 0.2f }, YELLOW = { 1, 0.8f, 0.22f }, BLUE = { 0.3f, 0.72f, 1 };
    /**
     * As in exterior.py: the floor of the liquid and its top; the light under the caps where the threads hang from (the bottom of
     * its collar, the radius of its dome); the radius of the glass.
     */
    private static final float FLOOR = 1.035f, LIQUID_TOP = 6.66f, LAMP = 6.72f, DOME = 0.30f, GLASS_R = 1.0f;
    /** By half of the brain: its threads; bubbles in each column. */
    private static final int THREADS = 11, BUBBLES = 16;

    /** (Made again each time the resources are loaded.) */
    public RenderExteriorVat(BlockEntityRendererFactory.Context ctx) {
        SmoothTexture.register(TEXTURE, DECALS);
    }

    /** What the vat looks like at a moment. */
    public static final class View {
        /** Ticks; the development of its brain, its charge (0 to 1); its state (NONE, GROWING, READY). */
        public float time, development, charge;
        public int state = GROWING;
        /** Who looks at it, in its space (its glass is brighter seen from the side, its threads face him). */
        public final Vector3f eye = new Vector3f(0, 1.6f, 8);
    }

    /** The angle of the vat around the vertical axis (degrees): its model has its front toward +z, toward who placed it. */
    static float angle(Direction front) {
        return switch (front) {
            case NORTH -> 180;
            case WEST -> -90;
            case EAST -> 90;
            default -> 0;
        };
    }

    @Override
    public void render(TileExteriorVat t, float tick, MatrixStack ms, VertexConsumerProvider vcp, int light, int overlay) {
        InfoBlockMulti info = t.getBlockInfo();
        World w = t.getWorld();
        if (info == null || !info.isLoaded() || info.getSubID() != 0 || w == null) {
            return;
        }
        Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d d = Vec3d.ofBottomCenter(t.getPos()).add(0, 4, 0).subtract(cam.getPos());
        Vector3f look = cam.getHorizontalPlane();
        if (d.x * look.x() + d.y * look.y() + d.z * look.z() < -5.5) {
            return;   // all of it is behind (the game doesn't check it for what is bigger than its block)
        }
        View v = new View();
        v.time = w.getTime() % 24000 + tick;
        v.development = (float) MathHelper.clamp(t.development, 0, 1);
        v.charge = (float) MathHelper.clamp(t.getEnergy() / t.getMaxEnergy(), 0, 1);
        v.state = t.isReady() ? READY : t.getEnergy() < TileExteriorVat.DEVELOP_COST ? NONE : GROWING;
        float angle = angle(info.getDir());
        Vec3d o = cam.getPos().subtract(Vec3d.ofBottomCenter(t.getPos()));
        v.eye.set((float) o.x, (float) o.y, (float) o.z).rotateY(-angle * MathHelper.RADIANS_PER_DEGREE);
        ms.push();
        ms.translate(0.5, 0, 0.5);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
        draw(ms, vcp, WorldRenderer.getLightmapCoordinates(w, t.getPos().up()), v, d.lengthSquared() < 28 * 28);
        ms.pop();
    }

    /**
     * In the space of the vat (its feet at y = 0, its front toward +z). near: its details, the bubbles, what is written on it.
     */
    public static void draw(MatrixStack ms, VertexConsumerProvider vcp, int light, View v, boolean near) {
        BoneModel model = BoneModel.get("exterior_vat");
        if (model == null) {
            return;
        }
        float seconds = v.time / 20;
        Matrix4f[] w = new Matrix4f[model.names.length];
        w[model.bone("base")] = new Matrix4f();
        w[model.bone("liquid")] = new Matrix4f();
        // its brain: as big as it is developed; it breathes, rises and falls, sways (each half a little otherwise)
        float size = (0.13f + 0.87f * v.development) * (1 + 0.012f * MathHelper.sin(2.2f * seconds));
        int[] halves = { model.bone("brain"), model.bone("brain2") };
        Matrix4f[] brains = new Matrix4f[halves.length];
        for (int i = 0; i < halves.length; ++i) {
            float bob = 0.06f * MathHelper.sin(0.7f * seconds + 1.9f * i), sway = 8 * MathHelper.sin(0.3f * seconds + 2.3f * i);
            w[halves[i]] = brains[i] = new Matrix4f().translation(model.pivots[halves[i]]).translate(0, bob, 0)
                    .rotateY(sway * MathHelper.RADIANS_PER_DEGREE).scale(size);
        }
        // its screen: how far its brain grew, then how far it is charged (its screen faces the front: the bar grows along x)
        int gauge = model.bone("gauge");
        float bar = v.development < 1 ? v.development : v.charge;
        if (bar > 0.005f) {
            w[gauge] = new Matrix4f().translation(model.pivots[gauge]).scale(bar, 1, 1);
        }
        float[] tone = v.state == NONE ? RED : v.state == READY ? BLUE : YELLOW;
        color(STATE, v.state == NONE ? 0.68f + 0.32f * MathHelper.sin(v.time * 0.15f) : v.state == READY ? 1 : 0.86f + 0.14f * MathHelper.sin(v.time * 0.25f),
                tone[0], tone[1], tone[2]);

        model.draw(ms, w, vcp.getBuffer(BODY), WHITE, k -> k < BRAIN, true, near, light, OverlayTexture.DEFAULT_UV);
        // (lit by the liquid it is in, as bright in the dark)
        model.draw(ms, w, vcp.getBuffer(BODY), WHITE, k -> k == BRAIN, true, near, LightmapTextureManager.MAX_LIGHT_COORDINATE,
                OverlayTexture.DEFAULT_UV);
        model.shine(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID)), LIT, k -> k >= LIGHT && k <= THREAD, false, near);
        // (in the liquid: before it, drawn after it they would be hidden behind its surface)
        threads(ms, vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID)), model, halves, brains, v, seconds);
        if (near) {
            bubbles(ms, vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(BUBBLE)), model, halves, v, seconds);
        }
        glass(ms, vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID)), model, w, v, light, LIQUID);
        if (near) {   // (on the inside of the glass: in front of the liquid, behind the glass)
            model.draw(ms, w, vcp.getBuffer(INNER), WHITE, k -> k == RESIDUE, true, true, light, OverlayTexture.DEFAULT_UV);
        }
        glass(ms, vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID)), model, w, v, light, GLASS);
        if (near) {
            model.draw(ms, w, vcp.getBuffer(MARKS), WHITE, k -> k == DECAL, true, true, light, OverlayTexture.DEFAULT_UV);
        }
    }

    private static void color(int material, float k, float r, float g, float b) {
        LIT[material][0] = r * k;
        LIT[material][1] = g * k;
        LIT[material][2] = b * k;
    }

    /**
     * Its glass (which: GLASS), clear, brighter where it is seen from the side; or its liquid (LIQUID), amber, which glows,
     * deeper there too, and brighter as the vat charges.
     */
    private static void glass(MatrixStack ms, VertexConsumer vc, BoneModel model, Matrix4f[] w, View view, int light, int which) {
        MatrixStack.Entry en = ms.peek();
        Vector3f p = new Vector3f(), n = new Vector3f(), look = new Vector3f();
        float bright = 0.80f + 0.20f * view.charge;
        for (BoneModel.Part part : model.parts) {
            Matrix4f m = w[part.bone()];
            if (m == null || part.material() != which) {
                continue;
            }
            float[] v = part.vertices();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                m.transformPosition(p.set(v[k], v[k + 1], v[k + 2]));
                m.transformDirection(n.set(v[k + 3], v[k + 4], v[k + 5])).normalize();
                float side = 1 - Math.abs(look.set(view.eye).sub(p).normalize().dot(n));
                if (which == LIQUID) {
                    vc.vertex(en, p.x, p.y, p.z).color(bright, 0.62f * bright, 0.22f * bright, 0.36f + 0.10f * view.charge + 0.34f * side * side)
                            .texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, 0, 1, 0);
                } else {
                    vc.vertex(en, p.x, p.y, p.z).color(0.82f, 0.92f, 1, 0.06f + 0.55f * side * side * side).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(en, 0, 1, 0);
                }
            }
        }
    }

    // ---- The threads of light: from the dome under each cap down into the brain, where they go into its top

    /** Where the threads go into a half (from its bone, full grown): points of the top of its model. */
    private static BoneModel anchorsOf;
    private static final List<Vector3f[]> ANCHORS = new ArrayList<>();

    private static Vector3f[] anchors(BoneModel model, int bone, int half) {
        if (anchorsOf != model) {
            anchorsOf = model;
            ANCHORS.clear();
        }
        while (ANCHORS.size() <= half) {
            ANCHORS.add(null);
        }
        if (ANCHORS.get(half) == null) {
            // the vertices of its top (a vertex is in each quad around it: once each), in an order that is the same each time
            List<Vector3f> top = new ArrayList<>();
            for (BoneModel.Part part : model.parts) {
                if (part.bone() != bone || part.material() != BRAIN) {
                    continue;
                }
                float[] v = part.vertices();
                for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                    Vector3f p = new Vector3f(v[k], v[k + 1], v[k + 2]).mul(0.985f);
                    if (v[k + 4] > 0.62f && top.stream().noneMatch(q -> q.distanceSquared(p) < 1e-8f)) {
                        top.add(p);
                    }
                }
            }
            top.sort((a, b) -> Float.compare(hash(a, half), hash(b, half)));
            // spread over its top: none too near another
            List<Vector3f> chosen = new ArrayList<>();
            for (float apart = 0.16f; chosen.size() < THREADS && apart > 0.01f; apart *= 0.7f) {
                for (Vector3f p : top) {
                    float d = apart;
                    if (chosen.size() < THREADS && chosen.stream().noneMatch(q -> q.distanceSquared(p) < d * d)) {
                        chosen.add(p);
                    }
                }
            }
            ANCHORS.set(half, chosen.toArray(new Vector3f[0]));
        }
        return ANCHORS.get(half);
    }

    private static float hash(Vector3f p, int half) {
        return hash(Math.round(p.x * 7919) * 31 + Math.round(p.y * 6271) * 977 + Math.round(p.z * 4813) * 7 + half * 101);
    }

    private static void threads(MatrixStack ms, VertexConsumer vc, BoneModel model, int[] halves, Matrix4f[] brains, View v, float seconds) {
        MatrixStack.Entry en = ms.peek();
        Vector3f start = new Vector3f(), end = new Vector3f(), dir = new Vector3f(), side = new Vector3f();
        Vector3f[] path = new Vector3f[17];
        for (int i = 0; i < path.length; ++i) {
            path[i] = new Vector3f();
        }
        for (int h = 0; h < halves.length; ++h) {
            Vector3f[] ends = anchors(model, halves[h], h);
            float x = model.pivots[halves[h]].x;
            for (int k = 0; k < ends.length; ++k) {
                int seed = 101 * h + 13 * k;
                brains[h].transformPosition(end.set(ends[k]));
                float a = (float) Math.atan2(end.x - x, end.z), tilt = 0.35f + 0.70f * hash(seed + 1);
                start.set(x + MathHelper.sin(a) * MathHelper.sin(tilt) * DOME * 0.98f, LAMP - MathHelper.cos(tilt) * DOME * 0.98f,
                        MathHelper.cos(a) * MathHelper.sin(tilt) * DOME * 0.98f);
                dir.set(end).sub(start);
                side.set(dir.z, 0, -dir.x);
                if (side.lengthSquared() < 1e-8f) {
                    side.set(1, 0, 0);
                }
                side.normalize();
                float amp = 0.04f + 0.07f * hash(seed + 2), waves = 1 + 1.2f * hash(seed + 3);
                float phase = 6.283f * hash(seed + 4) + seconds * (0.5f + 0.4f * hash(seed + 5));
                for (int i = 0; i < path.length; ++i) {
                    float t = i / (float) (path.length - 1);
                    float off = amp * MathHelper.sin(MathHelper.PI * t) * MathHelper.sin(6.283f * waves * t + phase);
                    path[i].set(dir).mul(t).add(start).add(side.x * off, 0, side.z * off);
                }
                ribbon(en, vc, path, v.eye, 0.07f, 0.16f);    // its glow
                ribbon(en, vc, path, v.eye, 0.022f, 0.95f);   // itself
            }
        }
    }

    /** A strip along the points, width wide, facing the eye, glowing. */
    private static void ribbon(MatrixStack.Entry en, VertexConsumer vc, Vector3f[] path, Vector3f eye, float width, float alpha) {
        Vector3f t = new Vector3f(), to = new Vector3f(), w0 = new Vector3f(), w1 = new Vector3f();
        for (int i = 0; i < path.length; ++i) {
            Vector3f p = path[i];
            t.set(path[Math.min(i + 1, path.length - 1)]).sub(path[Math.max(i - 1, 0)]);
            to.set(eye).sub(p);
            w1.set(t).cross(to);
            if (w1.lengthSquared() < 1e-10f) {
                w1.set(1, 0, 0);
            }
            w1.normalize(width / 2);
            if (i > 0) {
                Vector3f q = path[i - 1];
                glow(en, vc, q.x - w0.x, q.y - w0.y, q.z - w0.z, alpha);
                glow(en, vc, q.x + w0.x, q.y + w0.y, q.z + w0.z, alpha);
                glow(en, vc, p.x + w1.x, p.y + w1.y, p.z + w1.z, alpha);
                glow(en, vc, p.x - w1.x, p.y - w1.y, p.z - w1.z, alpha);
            }
            w0.set(w1);
        }
    }

    private static void glow(MatrixStack.Entry en, VertexConsumer vc, float x, float y, float z, float a) {
        float[] c = LIT[THREAD];
        vc.vertex(en, x, y, z).color(c[0], c[1], c[2], a).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    /** Small glowing bubbles rising in the liquid of each column, each time somewhere else. */
    private static void bubbles(MatrixStack ms, VertexConsumer vc, BoneModel model, int[] halves, View v, float seconds) {
        MatrixStack.Entry en = ms.peek();
        Vector3f p = new Vector3f(), to = new Vector3f(), r = new Vector3f(), u = new Vector3f();
        float[] c = LIT[EMIT];
        for (int h = 0; h < halves.length; ++h) {
            float x = model.pivots[halves[h]].x;
            for (int i = 0; i < BUBBLES; ++i) {
                int seed = 211 * h + 7 * i;
                float run = seconds * (0.07f + 0.09f * hash(seed + 1)) + hash(seed + 2), phase = run - MathHelper.floor(run);
                int round = MathHelper.floor(run);
                float d = (GLASS_R - 0.15f) * (float) Math.sqrt(hash(seed + 3 + 17 * round)), a = 6.283f * hash(seed + 5 + 31 * round) + phase * 1.5f;
                p.set(x + d * MathHelper.sin(a), FLOOR + 0.12f + phase * (LIQUID_TOP - FLOOR - 0.3f), d * MathHelper.cos(a));
                float s = 0.025f + 0.02f * hash(seed + 4), alpha = 0.75f * MathHelper.sin(MathHelper.PI * phase);
                to.set(v.eye).sub(p).normalize();
                r.set(to.z, 0, -to.x);
                if (r.lengthSquared() < 1e-8f) {
                    r.set(1, 0, 0);
                }
                r.normalize(s);
                u.set(to).cross(r).normalize(s);
                float[][] corners = { { -1, -1, 0, 1 }, { 1, -1, 1, 1 }, { 1, 1, 1, 0 }, { -1, 1, 0, 0 } };
                for (float[] q : corners) {
                    vc.vertex(en, p.x + r.x * q[0] + u.x * q[1], p.y + r.y * q[0] + u.y * q[1], p.z + r.z * q[0] + u.z * q[1])
                            .color(c[0], c[1], c[2], alpha).texture(q[2], q[3]).overlay(OverlayTexture.DEFAULT_UV)
                            .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
                }
            }
        }
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** Only the origin draws the vat: the other blocks are skipped before anything else. */
    @Override
    public boolean isInRenderDistance(TileExteriorVat t, Vec3d pos) {
        return t.isOrigin() && Vec3d.ofCenter(t.getPos()).isInRange(pos, getRenderDistance());
    }

    /** It is bigger than its block. */
    @Override
    public boolean rendersOutsideBoundingBox(TileExteriorVat t) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

}
