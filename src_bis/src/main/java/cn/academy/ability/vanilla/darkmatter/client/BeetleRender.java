package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.baba.client.BonePose;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * Draws the white beetle (client only): the model made with Blender after the white rhinoceros beetles of Kakine
 * Teitoku (Beetle 05: the novel's illustration, the event pictures of the game IF), look B chosen by the user on
 * 2026-12-16 (models/entity/white_beetle.bin, tools/darkmatter/beetle.py), its shading baked in
 * textures/entities/white_beetle.png. A white like porcelain with blue-grey shadows, shells in facets with sharp
 * edges; its great horn leans far forward, then stands up in a plate in a Y across (the black hexagonal hole, the red
 * mark of three dots); a head like a wedge pointing forward, round red eyes ringed with yellow (they shine), two long
 * fangs; a crook on the pronotum, a spike behind it, saw teeth along the elytra; six thin legs with even teeth.
 * Standing, its elytra are closed and its legs swing as it walks; flying, the elytra open, its clear wings beat and
 * its legs hang. The models drawn by code are kept aside in BeetleRenderV2 and BeetleRenderV1.
 */
public class BeetleRender extends LegacyEntityRender<EntityWhiteBeetle> {

    static final Identifier TEXTURE = Resources.getTexture("entities/white_beetle");
    /** White: the lights and the wings take their color from their vertices. */
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    private static final RenderLayer BODY = RenderLayer.of("academy_white_beetle", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));

    // The materials of the model (the order of materials() in beetle.py): all baked but the eyes, their rings, the wings
    private static final int EYE = 6, RING = 7, WING = 8, MATERIALS = 9;
    private static final float[][] WHITE = new float[MATERIALS][], LIGHTS = new float[MATERIALS][];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
        LIGHTS[EYE] = new float[] { 1.0f, 0.32f, 0.1f };
        LIGHTS[RING] = new float[] { 1.0f, 0.82f, 0.25f };
    }

    private static final float[] WING_COLOR = { 0.92f, 0.9f, 1.0f };

    /** The game draws the model this big (the model: blocks, its feet at y = 0, +z its front). */
    private static final float SCALE = 0.8f;
    // As in beetle.py: flying, the elytra turn up (around x) then out (around z) at their hinge; the legs: their coxa,
    // knee, ankle and claws (the left ones, x mirrored on the right); flying, where the knee goes (x: outward) and
    // where the rest of the leg hangs
    private static final float OPEN_UP = (float) Math.toRadians(16), OPEN_OUT = (float) Math.toRadians(52);
    private static final float[][][] LEGS = {
            { { 0.12f, 0.42f, 0.36f }, { 0.48f, 0.58f, 0.62f }, { 0.68f, 0.1f, 0.98f }, { 0.74f, 0.015f, 1.18f } },
            { { 0.15f, 0.4f, 0.04f }, { 0.64f, 0.6f, 0.12f }, { 0.98f, 0.1f, 0.26f }, { 1.15f, 0.015f, 0.32f } },
            { { 0.17f, 0.4f, -0.2f }, { 0.6f, 0.58f, -0.5f }, { 0.9f, 0.1f, -0.92f }, { 0.98f, 0.015f, -1.12f } } };
    private static final float[] KNEE_FLY = { -0.12f, -0.08f, 0 };
    private static final float[][] HANG = { { 0.05f, -1, 0.55f }, { 0.15f, -1, -0.05f }, { 0.1f, -1, -0.6f } };
    /** How far the legs swing while it walks (radians, around y). */
    private static final float STRIDE = 0.12f;
    /** The small details are skipped beyond this distance (squared). */
    private static final double DETAIL_DIST_SQ = 16 * 16;

    private Rig rig;

    public BeetleRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.6f;
        SmoothTexture.register(TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public void doRender(EntityWhiteBeetle e, double x, double y, double z, float yaw, float partialTicks) {
        BoneModel model = BoneModel.get("white_beetle");
        if (model == null) {
            return;
        }
        if (rig == null || rig.model != model) {
            rig = new Rig(model);
        }
        float time = (e.age + partialTicks) / 20f;
        float bodyYaw = MathHelper.lerpAngleDegrees(partialTicks, e.prevBodyYaw, e.bodyYaw);
        float fly = MathHelper.clamp(MathHelper.lerp(partialTicks, e.prevFlyAnim, e.flyAnim), 0, 1);
        double dx = e.getX() - e.prevX, dz = e.getZ() - e.prevZ;
        float moving = (float) Math.min(1, Math.sqrt(dx * dx + dz * dz) * 12);
        float beat = (float) Math.toRadians(25 + 30 * Math.sin(time * 45));
        Matrix4f[] w = rig.pose(fly, beat, time * 9, moving);

        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y + 0.05 * Math.sin(time * 3) * fly, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw)); // +z: its front
        if (e.deathTime > 0) { // it falls on its side
            float f = Math.min(1, MathHelper.sqrt((e.deathTime + partialTicks - 1) / 20f * 1.6f));
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 90));
        }
        ms.scale(SCALE, SCALE, SCALE);
        boolean near = x * x + y * y + z * z < DETAIL_DIST_SQ;
        int overlay = LivingEntityRenderer.getOverlay(e, 0);
        model.draw(ms, w, currentVertexConsumers.getBuffer(BODY), WHITE, m -> m < EYE, true, near, currentLight, overlay);
        model.shine(ms, w, currentVertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID)), LIGHTS, m -> m == EYE || m == RING,
                false, near);
        if (w[rig.wings[0]] != null) {
            wings(ms, currentVertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(SOLID)), model, w, 0.55f * fly, currentLight);
        }
        ms.pop();
    }

    /** The wings, clear: brighter where they are seen from the side (the camera is at the origin of ms). */
    private static void wings(MatrixStack ms, VertexConsumer vc, BoneModel model, Matrix4f[] w, float alpha, int light) {
        MatrixStack.Entry en = ms.peek();
        Vector3f p = new Vector3f(), n = new Vector3f();
        Matrix4f m = new Matrix4f();
        for (BoneModel.Part part : model.parts) {
            if (part.material() != WING || w[part.bone()] == null) {
                continue;
            }
            m.set(en.getPositionMatrix()).mul(w[part.bone()]);
            float[] v = part.vertices();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                m.transformPosition(p.set(v[k], v[k + 1], v[k + 2]));
                m.transformDirection(n.set(v[k + 3], v[k + 4], v[k + 5])).normalize();
                float side = 1 - Math.abs(n.dot(-p.x, -p.y, -p.z) / Math.max(1e-4f, p.length()));
                vc.vertex(p.x, p.y, p.z).color(WING_COLOR[0], WING_COLOR[1], WING_COLOR[2], alpha * (0.35f + 0.65f * side * side))
                        .texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(en, 0, 1, 0);
            }
        }
    }

    /** The bones of the model, and what doesn't change from a frame to the next. */
    private static final class Rig {
        final BoneModel model;
        final BonePose bones;
        /** Left, then right. */
        final int[] elytra = new int[2], wings = new int[2];
        final int[][] femurs = new int[3][2], tibias = new int[3][2], tarsi = new int[3][2];

        Rig(BoneModel model) {
            this.model = model;
            bones = new BonePose(model);
            for (int s = 0; s < 2; ++s) {
                String side = s == 0 ? "l" : "r";
                elytra[s] = model.bone("elytron_" + side);
                wings[s] = model.bone("wing_" + side);
                for (int i = 0; i < 3; ++i) {
                    femurs[i][s] = model.bone("femur" + i + side);
                    tibias[i][s] = model.bone("tibia" + i + side);
                    tarsi[i][s] = model.bone("tarsus" + i + side);
                }
            }
        }

        /** The matrices of the bones: flying (0 to 1), the beat of the wings (radians), the walk (its phase, how much). */
        Matrix4f[] pose(float fly, float beat, float walk, float moving) {
            for (int s = 0; s < 2; ++s) {
                int sg = s == 0 ? 1 : -1;
                bones.rot[elytra[s]].rotationX(OPEN_UP * fly).rotateZ(OPEN_OUT * fly * sg);
                bones.rot[wings[s]].rotationZ(sg * beat);
                for (int i = 0; i < 3; ++i) {
                    float swing = MathHelper.sin(walk + i * 2.1f + (sg > 0 ? MathHelper.PI : 0)) * STRIDE * (1 - fly) * moving;
                    leg(i, sg, fly, swing, bones.rot[femurs[i][s]], bones.rot[tibias[i][s]], bones.rot[tarsi[i][s]]);
                }
            }
            Matrix4f[] w = bones.solve(new Matrix4f());
            if (fly < 0.05f) { // folded under the elytra: not shown
                w[wings[0]] = null;
                w[wings[1]] = null;
            }
            return w;
        }
    }

    private static Vector3f at(float[] p, int sg) {
        return new Vector3f(p[0] * sg, p[1], p[2]);
    }

    /**
     * The rotations of the femur, the tibia and the tarsus of a leg (beetle.py, leg_turns): flying, the knee goes out
     * and the rest hangs under the body; walking, the whole leg swings around y.
     */
    private static void leg(int i, int sg, float fly, float swing, Quaternionf femur, Quaternionf tibia, Quaternionf tarsus) {
        float[][] l = LEGS[i];
        Vector3f c = at(l[0], sg), k = at(l[1], sg), a = at(l[2], sg), f = at(l[3], sg);
        Vector3f k2 = at(KNEE_FLY, sg).mul(fly).add(k);
        Quaternionf r1 = new Quaternionf().rotationTo(new Vector3f(k).sub(c), k2.sub(c));
        Vector3f hang = at(HANG[i], sg).normalize();
        Vector3f w2 = new Vector3f(a).sub(k).normalize().mul(1 - fly).add(new Vector3f(hang).mul(fly)).normalize();
        Quaternionf r2 = new Quaternionf().rotationTo(new Vector3f(a).sub(k), r1.conjugate(new Quaternionf()).transform(w2));
        Vector3f w3 = new Vector3f(f).sub(a).normalize().mul(1 - fly).add(new Vector3f(hang).mul(fly)).normalize();
        Quaternionf r12 = new Quaternionf(r1).mul(r2);
        Quaternionf r3 = new Quaternionf().rotationTo(new Vector3f(f).sub(a), r12.conjugate(new Quaternionf()).transform(w3));
        femur.rotationY(swing).mul(r1);
        tibia.set(r2);
        tarsus.set(r3);
    }

}
