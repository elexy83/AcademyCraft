package cn.academy.robot.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.baba.client.BonePose;
import cn.academy.enemy.client.BoneModel;
import cn.academy.robot.EntityCleaningRobot;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.util.Arrays;

/**
 * Draws a cleaning robot (client only): the model made with Blender after the anime Railgun
 * (models/entity/cleaning_robot.bin, tools/robot/robots.py, look A chosen by the user), its shading baked in
 * textures/entities/cleaning_robot.png. A cream metal cylinder twice as tall as wide between two thick white rims (its
 * lid, its top sunk in it, and its foot), the slit of its camera on its front, exhaust vents on its back, and its round
 * mop of yellow strips spread on the ground (turning as it rolls). It tilts back a little when it swallows something,
 * and shakes when it is hit.
 */
public class CleaningRobotRender extends LegacyEntityRender<EntityCleaningRobot> {

    static final Identifier TEXTURE = Resources.getTexture("entities/cleaning_robot");
    private static final RenderLayer BODY = RenderLayer.of("academy_cleaning_robot", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    /** The vertex colors of the materials of the model (cr_materials in robots.py): all in the texture. */
    private static final float[][] WHITE = new float[6][];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
    }

    /** How much the mop turns for the angle EntityCleaningRobot#mopAngle (radians). */
    private static final float MOP_TURN = 0.25f;
    /** The small details are skipped beyond this distance (squared). */
    private static final double DETAIL_DIST_SQ = 16 * 16;

    private BonePose bones;
    private int mop;

    public CleaningRobotRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.3f;
        SmoothTexture.register(TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public void doRender(EntityCleaningRobot e, double x, double y, double z, float yaw, float partialTicks) {
        BoneModel model = BoneModel.get("cleaning_robot");
        if (model == null) {
            return;
        }
        if (bones == null || bones.model != model) {
            bones = new BonePose(model);
            mop = model.bone("mop");
        }
        bones.rot[mop].rotationY(MOP_TURN * MathHelper.lerp(partialTicks, e.prevMopAngle, e.mopAngle));
        Matrix4f[] w = bones.solve(new Matrix4f());
        float bodyYaw = MathHelper.lerpAngleDegrees(partialTicks, e.prevBodyYaw, e.bodyYaw);

        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw)); // +z: its front
        if (e.hurtTime > 0) { // it shakes when hit
            float h = e.hurtTime - partialTicks;
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (Math.sin(h * 1.6) * h * 0.8)));
        }
        if (e.tiltTicks > 0) { // it tilts back on its rear edge to swallow something
            double t = (e.tiltTicks - partialTicks) / 10.0;
            ms.translate(0, 0, -0.22);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (-12 * Math.sin(Math.PI * MathHelper.clamp(t, 0, 1)))));
            ms.translate(0, 0, 0.22);
        }
        model.draw(ms, w, currentVertexConsumers.getBuffer(BODY), WHITE, m -> true, true, x * x + y * y + z * z < DETAIL_DIST_SQ,
                currentLight, OverlayTexture.DEFAULT_UV);
        ms.pop();
    }

}
