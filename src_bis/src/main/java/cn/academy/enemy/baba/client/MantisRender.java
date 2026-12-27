package cn.academy.enemy.baba.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.baba.EntityMantis;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/**
 * Draws the Type: Mantis (client only) with its model and its baked texture (models/entity/mantis.bin,
 * textures/entities/mantis.png: tools/baba/mantis_blender.py on the skeleton of tools/baba/mantis.py), posed every
 * frame from parameters eased toward its current action (EntityMantis#poseGoal): its six-legged walk (the body rolling
 * and dipping with its steps), its breathing and the sway of its abdomen, its head and neck following its target, the
 * wind-up, fast slash and slow recovery of its white blades (one, the other, both), the reach of a grab and the target
 * held up then flung, the lowered stance of its slide, the stun against a wall, the pod of ports aiming its volleys,
 * the roar of its second phase (its eyes turn red), its collapse.
 */
public class MantisRender extends LegacyEntityRender<EntityMantis> {

    static final Identifier TEXTURE = Resources.getTexture("entities/mantis");
    private static final RenderLayer BODY = RenderLayer.of("academy_mantis", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    /** ARMOR, ARMOR_HI, UNDER, BLADE, JOINT, PORT, CABLE, PAD, GOLD (see mantis_blender.py): in the texture; then its eyes, a light
     *  (turquoise, red in its second phase). */
    private static final int EYE = 9, MATERIALS = 10;
    private static final float[][] WHITE = new float[MATERIALS][], LIT = new float[MATERIALS][], LIT_P2 = new float[MATERIALS][];
    private static final double DETAIL_DIST_SQ = 40 * 40;

    static {
        java.util.Arrays.fill(WHITE, new float[] { 1, 1, 1 });
        java.util.Arrays.fill(LIT, new float[] { 0.28f, 0.95f, 0.82f });
        java.util.Arrays.fill(LIT_P2, new float[] { 1.0f, 0.2f, 0.12f });
    }

    private Rig rig;

    public MantisRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 2.0f;
        SmoothTexture.register(TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public void doRender(EntityMantis e, double x, double y, double z, float yaw, float pt) {
        BoneModel model = BoneModel.get("mantis");
        if (model == null) {
            return;
        }
        if (rig == null || rig.model != model) {
            rig = new Rig(model);
        }
        float bodyYaw = MathHelper.lerpAngleDegrees(pt, e.prevBodyYaw, e.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(pt, e.prevHeadYaw, e.headYaw);
        float headRel = MathHelper.clamp(MathHelper.wrapDegrees(headYaw - bodyYaw), -50, 50);
        Matrix4f[] w = pose(rig, e, pt, headRel, MathHelper.lerp(pt, e.prevPitch, e.getPitch()));
        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        boolean details = x * x + y * y + z * z < DETAIL_DIST_SQ;
        model.draw(ms, w, currentVertexConsumers.getBuffer(BODY), WHITE, m -> m != EYE, true, details, currentLight,
                LivingEntityRenderer.getOverlay(e, 0));
        // the glowing eyes: an emissive layer that draws both sides of their faces (the culling of the eyes layer showed only
        // their far half, inside the head)
        model.draw(ms, w, currentVertexConsumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(GreatDaneRender.SOLID)),
                e.isPhase2() ? LIT_P2 : LIT, m -> m == EYE,
                false, details, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        ms.pop();
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static Matrix4f[] pose(Rig r, EntityMantis e, float pt, float headRel, float headPitch) {
        BonePose p = new BonePose(r.model);
        float phi = e.limbAnimator.getPos(pt) * 0.5f;
        float sp = Math.min(1, e.limbAnimator.getSpeed(pt) * 2);
        float time = e.age + pt;
        float[] a = new float[EntityMantis.A_COUNT];
        for (int i = 0; i < a.length; ++i) {
            a[i] = MathHelper.lerp(pt, e.prevAnim[i], e.anim[i]);
        }
        float grab = a[EntityMantis.A_GRAB], slide = a[EntityMantis.A_SLIDE], pod = a[EntityMantis.A_POD];
        float lift = a[EntityMantis.A_LIFT], shake = a[EntityMantis.A_SHAKE];
        float death = e.deathTime > 0 ? smooth((e.deathTime - 1 + pt) / 18f) : 0;
        slide = Math.max(slide, death * 1.4f);
        // its life: breathing, the abdomen swaying, the forelegs shifting; the body rolls and dips with its steps
        float breathe = MathHelper.sin(time * 0.07f), sway = MathHelper.sin(time * 0.045f);
        float wobble = shake * 0.12f * MathHelper.sin(time * 2.1f);
        float roll = 0.035f * MathHelper.sin(phi) * sp, dip = 0.04f * MathHelper.sin(2 * phi) * sp;
        float yawRad = -headRel * MathHelper.RADIANS_PER_DEGREE, pitchRad = headPitch * MathHelper.RADIANS_PER_DEGREE;

        p.off[r.root].set(0, dip + 0.015f * breathe - 0.45f * slide - 0.5f * death, 0);
        p.rot[r.root].rotateZ(roll);
        p.rot[r.body].rotateX(0.08f * slide - 0.1f * lift + 0.15f * death + 0.012f * breathe).rotateY(wobble);
        p.rot[r.abdomen].rotateY(0.05f * MathHelper.sin(phi) * sp + 0.03f * sway)
                .rotateX(-0.06f * slide + 0.2f * death - 0.02f * breathe);
        p.rot[r.neck].rotateY(0.4f * yawRad).rotateX(0.2f * slide + 0.12f * grab - 0.25f * lift + 0.3f * death + 0.012f * breathe)
                .rotateZ(wobble * 0.5f);
        p.rot[r.head].rotateY(0.6f * yawRad + wobble * 2).rotateX(0.6f * pitchRad - 0.1f * grab - 0.2f * lift);
        p.rot[r.pod].rotateX(pod);
        for (int i = 0; i < 2; ++i) {
            int s = i == 0 ? -1 : 1;
            float raise = a[i == 0 ? EntityMantis.A_RAISE_R : EntityMantis.A_RAISE_L];
            float swing = a[i == 0 ? EntityMantis.A_SWING_R : EntityMantis.A_SWING_L];
            float idle = 0.04f * MathHelper.sin(time * 0.06f + i * 1.3f) * (1 - death);
            p.rot[r.foreCoxa[i]].rotateX(-0.5f * raise - 0.3f * grab + 0.4f * death + idle).rotateY(-0.25f * s * grab);
            p.rot[r.foreFemur[i]].rotateX(-0.6f * raise + 0.5f * swing - 0.2f * grab + 0.5f * death).rotateY(0.2f * s * grab);
            p.rot[r.foreTibia[i]].rotateX(-1.1f * swing + 0.4f * raise - 0.3f * grab + 0.5f * idle).rotateZ(-0.5f * s * grab);
            for (int k = 0; k < 2; ++k) {
                float ph = phi + (k == 0 ? 0 : MathHelper.PI) + (s < 0 ? 0 : MathHelper.PI);
                float lf = Math.max(0, MathHelper.sin(ph)) * 0.35f * sp;
                p.rot[r.femur[k][i]].rotateY(0.25f * MathHelper.cos(ph) * sp * s).rotateZ(lf * s - 0.2f * slide * s);
                p.rot[r.tibia[k][i]].rotateZ(-lf * 0.6f * s + 0.3f * slide * s);
            }
        }
        return p.solve(new Matrix4f());
    }

    /** The bones of the model. */
    private static final class Rig {
        final BoneModel model;
        final int root, body, abdomen, neck, head, pod;
        final int[] foreCoxa = new int[2], foreFemur = new int[2], foreTibia = new int[2];
        final int[][] femur = new int[2][2], tibia = new int[2][2];

        Rig(BoneModel m) {
            model = m;
            root = m.bone("root");
            body = m.bone("body");
            abdomen = m.bone("abdomen");
            neck = m.bone("neck");
            head = m.bone("head");
            pod = m.bone("pod");
            String[] sides = { "r", "l" };
            String[] pairs = { "mid", "hind" };
            for (int i = 0; i < 2; ++i) {
                foreCoxa[i] = m.bone("fore_coxa_" + sides[i]);
                foreFemur[i] = m.bone("fore_femur_" + sides[i]);
                foreTibia[i] = m.bone("fore_tibia_" + sides[i]);
                for (int k = 0; k < 2; ++k) {
                    femur[k][i] = m.bone(pairs[k] + "_femur_" + sides[i]);
                    tibia[k][i] = m.bone(pairs[k] + "_tibia_" + sides[i]);
                }
            }
        }
    }

}
