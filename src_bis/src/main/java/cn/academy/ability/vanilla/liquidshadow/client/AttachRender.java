package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.LiquidShadowData;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.add;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.addScaled;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.cross;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.scale;
import static cn.academy.ability.vanilla.liquidshadow.client.LiquidMath.unit;

/**
 * Draws what a Liquid Shadow player's liquid shapes around him (client only), the modelled weapons of the sheets
 * (LiquidModel) and the liquid they gather from (LiquidForms): the great hammer of the approved animatic v6
 * (HammerAnim: formed while it is wound back, set behind him, slammed into the ground in front, melting back into his
 * hands; in first person beside the head while it is charged, so that it doesn't hide the view); the javelin held in
 * his hand drawn back while aiming (above his head in first person), the liquid running out of the hand into it.
 */
public class AttachRender extends LegacyEntityRender<EntityLSAttach> {

    private static final Vec3d UP = new Vec3d(0, 1, 0);
    /** The javelin takes shape in that time (21D's "shling"). */
    private static final double JAVELIN_FORM = 0.47;
    /** Where the javelin model's tip is, from the hand. */
    static final double JAVELIN_TIP = 1.39;

    private static final HammerAnim.State HS = new HammerAnim.State();
    private static final LiquidModel.Pose POSE = new LiquidModel.Pose();
    private static final HeadShiver SHIVER = new HeadShiver();

    public AttachRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityLSAttach e, double x, double y, double z, float yaw, float partialTicks) {
        PlayerEntity player = e.player;
        if (player == null) {
            return;
        }
        LiquidShadowData data = LiquidShadowData.get(player);
        double time = GameTimer.getTime();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Vec3d pos = e.getLerpedPos(partialTicks), pp = player.getLerpedPos(partialTicks);
        GL11.glTranslated(pp.x - pos.x, pp.y - pos.y, pp.z - pos.z);
        LiquidShapes.Sink sink = LiquidMetal.sink(currentVertexConsumers, currentLight,
                LiquidMetal.outlineWidth(LiquidMetal.camera().length()));
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean firstPerson = player == mc.getCameraEntity() && mc.options.getPerspective().isFirstPerson();

        HammerAnim.update(e, data.hammer, time);
        HammerAnim.state(e, time, HS);
        if (HS.visible) {
            hammer(sink, player, partialTicks, HS, time, firstPerson);
        }
        if (data.javelin) {
            if (e.javelinSince == 0) {
                e.javelinSince = time;
            }
            javelin(sink, player, pp, partialTicks, (time - e.javelinSince) / JAVELIN_FORM, firstPerson);
        } else {
            e.javelinSince = 0;
        }
        GL11.glPopMatrix();
    }

    /**
     * The javelin being aimed, on the side of the main hand:
     * <ul>
     *     <li>in first person (the player himself), above the head on that side, pointing forward: its front half
     *     comes into the top corner of the screen (placed in the frame of the head, so it stays where he sees it)</li>
     *     <li>seen by the others or in third person, in the hand of the throwing arm drawn back (the pose of
     *     LSClient#javelinPose): the shoulder turns with the body, the arm with the head; it passes beside the head,
     *     pointing where the player looks and a little up, like a javelin about to be thrown</li>
     * </ul>
     * g: 0..1 the liquid gathering, then the javelin. Drawn relative to the player's feet (pp).
     */
    private static void javelin(LiquidShapes.Sink sink, PlayerEntity player, Vec3d pp, float partialTicks, double g,
                                boolean firstPerson) {
        if (g <= 0.02) {
            return;
        }
        float yaw = player.getYaw(partialTicks), pitch = player.getPitch(partialTicks);
        Vec3d fwd = Vec3d.fromPolar(pitch, yaw), up = Vec3d.fromPolar(pitch - 90, yaw), left = up.crossProduct(fwd);
        // +1: the main hand is the left one, -1: the right one (along "left")
        double side = player.getMainArm() == net.minecraft.util.Arm.LEFT ? 1 : -1;
        Vec3d hand, dir;
        if (firstPerson) {
            Vec3d eye = player.getCameraPosVec(partialTicks).subtract(pp);
            Vec3d tail = head(eye, fwd, up, left, -0.45, 0.46, 0.5 * side);
            Vec3d tip = head(eye, fwd, up, left, 1.25, 0.27, 0.31 * side);
            dir = tip.subtract(tail).normalize();
            hand = tip.subtract(dir.multiply(JAVELIN_TIP));
        } else {
            double bodyYaw = Math.toRadians(MathHelper.lerpAngleDegrees(partialTicks, player.prevBodyYaw, player.bodyYaw));
            Vec3d bodyLeft = new Vec3d(Math.cos(bodyYaw), 0, Math.sin(bodyYaw));
            Vec3d fwdH = Vec3d.fromPolar(0, yaw);
            // the shoulder (lower when sneaking), then the hand at the end of the raised arm (LSClient.ARM_BACK)
            Vec3d shoulder = new Vec3d(0, player.isInSneakingPose() ? 1.1 : 1.29, 0).add(bodyLeft.multiply(0.4 * side));
            double arm = 0.53, back = arm * Math.sin(LSClient.ARM_BACK), rise = -arm * Math.cos(LSClient.ARM_BACK);
            hand = shoulder.subtract(fwdH.multiply(back)).add(0, rise, 0);
            dir = fwd.add(UP.multiply(0.4)).normalize();
        }
        POSE.set(new double[] { hand.x, hand.y, hand.z }, new double[] { dir.x, dir.y, dir.z }, new double[] { 0, 1, 0 }, 1);
        if (g < 1) {
            LiquidForms.javelin(sink, POSE, g);
        } else {
            sink.model(LiquidModel.get(LiquidModel.JAVELIN), POSE, null);
        }
    }

    /** A point given in the frame of the head: forward, up and left of the eye. */
    private static Vec3d head(Vec3d eye, Vec3d fwd, Vec3d up, Vec3d left, double f, double u, double l) {
        return eye.add(fwd.multiply(f)).add(up.multiply(u)).add(left.multiply(l));
    }

    /**
     * The hammer held by both hands (HammerAnim): the grip where the arms' pitch brings the hands, the haft at its
     * angle in the plane of the swing, the head across it in that plane (one of its faces strikes the ground). In
     * first person it is charged beside the head on the main hand's side, and comes to the middle as it is slammed.
     */
    private static void hammer(LiquidShapes.Sink sink, PlayerEntity player, float pt, HammerAnim.State s, double time,
                               boolean firstPerson) {
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(pt, player.prevBodyYaw, player.bodyYaw));
        double[] f = { -Math.sin(yaw), 0, Math.cos(yaw) }, left = { Math.cos(yaw), 0, Math.sin(yaw) }, up = { 0, 1, 0 };
        double[] g = HammerAnim.grip(s.pitch);
        double[] G = add(scale(f, g[0]), scale(up, g[1]));
        if (firstPerson) {
            double side = player.getMainArm() == net.minecraft.util.Arm.LEFT ? 1 : -1;
            G = addScaled(G, left, 0.45 * side * (1 - s.center));
        }
        if (s.tremble > 0) { // the charge building up
            G = add(G, scale(new double[] { Math.sin(time * 61), Math.sin(time * 53 + 1), Math.sin(time * 47 + 2) },
                    0.012 * s.tremble));
        }
        double[] hd = HammerAnim.haft(s.theta);
        double[] d = add(add(scale(left, hd[0]), scale(f, hd[1])), scale(up, hd[2]));
        double[] h = unit(cross(d, left));
        if (s.form < 1) {
            LiquidForms.hammer(sink, POSE.set(G, d, h, 1), s.form);
        } else {
            POSE.set(G, d, h, s.scale);
            SHIVER.k = 1 + s.shiver;
            sink.model(LiquidModel.get(LiquidModel.HAMMER), POSE, s.shiver != 0 ? SHIVER : null);
        }
    }

    /** The hammer's head shivering: scaled round its centre (z 1.8 in the model), the haft as it is. */
    private static final class HeadShiver implements LiquidModel.Deform {

        double k = 1;

        @Override
        public void apply(float x, float y, float z, float[] out) {
            double m = 1 + (k - 1) * LiquidMath.smoothstep(1.35, 1.55, z);
            out[0] = (float) (x * m);
            out[1] = (float) (y * m);
            out[2] = (float) (1.8 + (z - 1.8) * m);
        }

    }

}
