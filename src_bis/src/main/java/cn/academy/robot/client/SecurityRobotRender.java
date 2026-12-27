package cn.academy.robot.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.baba.client.BonePose;
import cn.academy.enemy.client.BoneModel;
import cn.academy.robot.EntitySecurityRobot;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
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
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * Draws a security robot (client only): the model made with Blender after the anime and the game IF
 * (models/entity/security_robot.bin, tools/robot/robots.py, look B chosen by the user), its shading baked in
 * textures/entities/security_robot.png. A pale blue-grey body like a cup under a wide flared lid, a small blue siren on
 * top, a dark window with an oval green eye (red when it attacks), the panel line under it, the hatch of the net
 * launcher under the siren (open while it fires). Its three feet (the two sides a little forward, one at the back)
 * stand folded in recesses of the body; unfolding, each one swings out on its strut and the body rises, the recesses
 * left empty and dark. The lowest ball under a foot stays on the ground.
 */
public class SecurityRobotRender extends LegacyEntityRender<EntitySecurityRobot> {

    static final Identifier TEXTURE = Resources.getTexture("entities/security_robot");
    /** White: the lights take their color from their vertices. */
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    private static final RenderLayer BODY = RenderLayer.of("academy_security_robot", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));

    // The materials of the model (the order of sr_materials in robots.py): all baked but the eye, its glint, the siren
    private static final int EYE = 9, GLINT = 10, SIREN = 11, MATERIALS = 12;
    private static final float[] EYE_CALM = { 0.26f, 0.9f, 0.48f }, EYE_ALERT = { 1.0f, 0.24f, 0.16f }, GLINT_COLOR = { 0.92f, 1.0f, 0.95f },
            SIREN_CALM = { 0.3f, 0.45f, 0.86f }, SIREN_ON = { 0.45f, 0.72f, 1.0f }, SIREN_OFF = { 0.16f, 0.27f, 0.66f };
    private static final float[][] WHITE = new float[MATERIALS][];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
    }

    // The legs, as in robots.py: their angles (from the front toward +x), how far the struts swing out and the feet
    // turn back when unfolded (radians), the ball under each foot (its radius, how far it is from the axis); the hatch
    private static final float[] LEG_ANGLES = { (float) Math.toRadians(80), (float) Math.toRadians(-80), MathHelper.PI };
    private static final float THETA = (float) Math.toRadians(125), PHI = (float) Math.toRadians(-12), HATCH = (float) Math.toRadians(100);
    private static final float BALL = 0.04f, BALL_R = 0.2f;
    /** Ticks of the hatch opened to fire a net (EntitySecurityRobot#hatchTicks starts there). */
    private static final float HATCH_TICKS = 14;
    /** The small details are skipped beyond this distance (squared). */
    private static final double DETAIL_DIST_SQ = 16 * 16;

    private Rig rig;

    public SecurityRobotRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.45f;
        SmoothTexture.register(TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public void doRender(EntitySecurityRobot e, double x, double y, double z, float yaw, float partialTicks) {
        BoneModel model = BoneModel.get("security_robot");
        if (model == null) {
            return;
        }
        if (rig == null || rig.model != model) {
            rig = new Rig(model);
        }
        float t = MathHelper.lerp(partialTicks, e.prevDeployAnim, e.deployAnim);
        float unfold = t * t * (3 - 2 * t);
        float left = e.hatchTicks - partialTicks;   // the hatch opens fast, then closes
        float open = e.hatchTicks > 0 ? MathHelper.clamp(Math.min((HATCH_TICKS - left) / 3, left / 4), 0, 1) : 0;
        Matrix4f[] w = rig.pose(unfold, open);
        float headYaw = MathHelper.lerpAngleDegrees(partialTicks, e.prevHeadYaw, e.headYaw);

        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-headYaw)); // +z: its front
        if (e.deathTime > 0) { // it falls on its side
            float f = Math.min(1, MathHelper.sqrt((e.deathTime + partialTicks - 1) / 20f * 1.6f));
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 90));
        }
        boolean near = x * x + y * y + z * z < DETAIL_DIST_SQ;
        int overlay = LivingEntityRenderer.getOverlay(e, 0);
        model.draw(ms, w, currentVertexConsumers.getBuffer(BODY), WHITE, m -> m < EYE, true, near, currentLight, overlay);
        // the lights: the eye always shines, the siren only in alert (blinking)
        boolean alert = e.isAlert();
        float[][] colors = new float[MATERIALS][];
        colors[EYE] = alert ? EYE_ALERT : EYE_CALM;
        colors[GLINT] = GLINT_COLOR;
        colors[SIREN] = !alert ? SIREN_CALM : ((e.age + partialTicks) / 20.0 * 4) % 1 < 0.5 ? SIREN_ON : SIREN_OFF;
        VertexConsumer lights = currentVertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID));
        model.shine(ms, w, lights, colors, m -> m == EYE || m == GLINT || alert && m == SIREN, false, near);
        if (!alert) {
            model.draw(ms, w, lights, colors, m -> m == SIREN, false, near, currentLight, overlay);
        }
        ms.pop();
    }

    /** The bones of the model, and what doesn't change from a frame to the next. */
    private static final class Rig {
        final BoneModel model;
        final BonePose bones;
        final int hatch;
        final int[] struts = new int[3], feet = new int[3];
        /** The axis each leg swings around (along the body, toward its left), the center of its ball (in its foot's space). */
        final Vector3f[] axes = new Vector3f[3], balls = new Vector3f[3];

        Rig(BoneModel model) {
            this.model = model;
            bones = new BonePose(model);
            hatch = model.bone("hatch");
            for (int k = 0; k < 3; ++k) {
                float a = LEG_ANGLES[k];
                struts[k] = model.bone("strut" + k);
                feet[k] = model.bone("foot" + k);
                axes[k] = new Vector3f(MathHelper.cos(a), 0, -MathHelper.sin(a));
                balls[k] = new Vector3f(MathHelper.sin(a) * BALL_R, BALL, MathHelper.cos(a) * BALL_R).sub(model.pivots[feet[k]]);
            }
        }

        /** The matrices of the bones, the feet unfolded (0 to 1), the hatch open (0 to 1), standing on the lowest ball. */
        Matrix4f[] pose(float unfold, float open) {
            bones.rot[hatch].rotationX(-HATCH * open);
            for (int k = 0; k < 3; ++k) {
                Vector3f t = axes[k];
                bones.rot[struts[k]].rotationAxis(THETA * unfold, t.x, t.y, t.z);
                bones.rot[feet[k]].rotationAxis((PHI - THETA) * unfold, t.x, t.y, t.z);
            }
            Matrix4f[] w = bones.solve(new Matrix4f());
            float low = Float.MAX_VALUE;
            for (int k = 0; k < 3; ++k) {
                low = Math.min(low, w[feet[k]].transformPosition(new Vector3f(balls[k])).y);
            }
            return bones.solve(new Matrix4f().translation(0, BALL - low, 0));
        }
    }

}
