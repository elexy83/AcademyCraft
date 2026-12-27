package cn.academy.enemy.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.EntityPoweredSuit;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.LightmapTextureManager;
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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws a HsPS-15 powered suit (client only): its detailed model ({@link SuitModel}, after Haimura Kiyotaka's design
 * sheets), posed every frame from the state of the entity. The legs walk heavily (forward kinematics), the arms hold
 * the anti-barrier revolver shotgun (two bone inverse kinematics: the right hand on the grip, the left one under the
 * frame), and the gun blends between its poses: lowered on patrol, aimed at the target (the torso turns its left
 * shoulder forward, the helmet keeps facing the target), kicked by the recoil, and over the right shoulder to reload
 * (the drawer of the backpack slides out under the drum, which turns chamber by chamber). Tucked legs in its leaps, a
 * crouch when it lands, a flinch when hit, knees buckling then a fall on its back when destroyed; a muzzle flash.
 * The poses are previewed outside the game by suit_pose.py (same logic). All its colors are in the baked texture of
 * its camouflage (one by camouflage, the same blotches).
 */
public class PoweredSuitRender extends LegacyEntityRender<EntityPoweredSuit> {

    /** White: the muzzle flash takes its color from its vertices. */
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    /** The baked textures (textures/entities/hsps15_[camouflage].png), and their layers, by camouflage. */
    private static final Identifier[] TEXTURES = new Identifier[EntityPoweredSuit.CAMOS.length];
    private static final Map<String, RenderLayer> LAYERS = new HashMap<>();
    /** The vertex colors of the materials ({@link SuitModel}): all in the textures. */
    static final float[][] WHITE = new float[SuitModel.MATERIALS][];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
        for (int i = 0; i < TEXTURES.length; ++i) {
            String camo = EntityPoweredSuit.CAMOS[i];
            TEXTURES[i] = Resources.getTexture("entities/hsps15_" + camo);
            LAYERS.put(camo, RenderLayer.of("academy_hsps15_" + camo, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
                    VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                            .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                            .texture(new RenderPhase.Texture(TEXTURES[i], true, true))
                            .transparency(RenderPhase.NO_TRANSPARENCY)
                            .cull(RenderPhase.DISABLE_CULLING)
                            .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                            .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                            .build(true)));
        }
    }

    /** The small details are skipped beyond this distance (squared). */
    private static final double DETAIL_DIST_SQ = 24 * 24;

    // The gun's poses in the body frame (relative to the torso's pivot, its twist undone)
    private static final Vector3f AIM_POS = new Vector3f(-0.12f, 0.21f, 0.45f), LOW_POS = new Vector3f(-0.25f, -0.08f, 0.36f),
            REL_POS = new Vector3f(-0.42f, 0.764f, -0.176f);
    private static final Quaternionf LOW_ROT = new Quaternionf().rotateY(0.45f).rotateX(0.6f),
            REL_ROT = new Quaternionf().rotateX(-2.22f);
    /** The torso turns its left shoulder forward when it aims (radians). */
    private static final float TWIST = -0.32f;
    // The hands on the gun (gun space): the wrists, the axis of the grip, the fingers of the left hand; the muzzle
    private static final Vector3f RIGHT_GRIP = new Vector3f(-0.045f, 0.09f, 0), LEFT_GRIP = new Vector3f(0.08f, -0.04f, 0.25f),
            GRIP_AXIS = new Vector3f(0, -0.952f, -0.305f), LEFT_FINGERS = new Vector3f(-0.894f, 0.447f, 0),
            MUZZLE = new Vector3f(0, 0.22f, 0.9f);

    private Rig rig;

    public PoweredSuitRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.8f;
        SmoothTexture.register(TEXTURES);   // (made again each time the resources are loaded; the gun item uses them too)
    }

    /** The layer of the suits of a camouflage ({@link EntityPoweredSuit#CAMOS}). */
    static RenderLayer layer(String camo) {
        return LAYERS.getOrDefault(camo, LAYERS.get(EntityPoweredSuit.CAMOS[0]));
    }

    @Override
    public void doRender(EntityPoweredSuit e, double x, double y, double z, float yaw, float pt) {
        BoneModel model = SuitModel.get();
        if (model == null) {
            return;
        }
        if (rig == null || rig.model != model) {
            rig = new Rig(model);
        }
        float bodyYaw = MathHelper.lerpAngleDegrees(pt, e.prevBodyYaw, e.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(pt, e.prevHeadYaw, e.headYaw);
        Matrix4f[] w = pose(rig, e, pt, MathHelper.clamp(MathHelper.wrapDegrees(headYaw - bodyYaw), -70, 70));

        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw)); // +z: forward
        model.draw(ms, w, currentVertexConsumers.getBuffer(layer(e.getCamo())), WHITE, m -> true, true,
                x * x + y * y + z * z < DETAIL_DIST_SQ, currentLight, LivingEntityRenderer.getOverlay(e, 0));
        if (e.recoilTicks > 3 || e.blankTicks > 7) {
            flash(ms, w[rig.gun], e);
        }
        ms.pop();
    }

    /** The muzzle flash: a star of flames along the barrel and a bright disc (bigger for a blank shot). */
    private void flash(MatrixStack ms, Matrix4f gun, EntityPoweredSuit e) {
        boolean blank = e.blankTicks > 7;
        float len = blank ? 0.9f : 0.55f, rad = blank ? 0.32f : 0.18f;
        VertexConsumer vc = currentVertexConsumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        ms.push();
        ms.multiplyPositionMatrix(gun);
        ms.translate(MUZZLE.x, MUZZLE.y, MUZZLE.z);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(e.age * 37 % 360));
        MatrixStack.Entry en = ms.peek();
        for (int k = 0; k < 3; ++k) {
            float a = MathHelper.PI * k / 3, cx = MathHelper.cos(a) * rad, cy = MathHelper.sin(a) * rad;
            flashVertex(vc, en, -cx, -cy, 0, 0.95f);
            flashVertex(vc, en, cx, cy, 0, 0.95f);
            flashVertex(vc, en, cx * 0.3f, cy * 0.3f, len, 0);
            flashVertex(vc, en, -cx * 0.3f, -cy * 0.3f, len, 0);
        }
        for (int k = 0; k < 2; ++k) {
            float a = MathHelper.PI / 4 * k, r = rad * 1.2f;
            for (int i = 0; i < 4; ++i) {
                float b = a + MathHelper.PI / 2 * i;
                flashVertex(vc, en, MathHelper.cos(b) * r, MathHelper.sin(b) * r, 0.02f, 0.7f);
            }
        }
        ms.pop();
    }

    private static void flashVertex(VertexConsumer vc, MatrixStack.Entry en, float x, float y, float z, float alpha) {
        float f = alpha > 0 ? 1 : 0;
        vc.vertex(en, x, y, z).color(1f, 0.55f + 0.37f * f, 0.15f + 0.45f * f, alpha).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, 0, 0, 1);
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** A frame of a limb: its rest axes (down, x, z) taken to (a, b, c), at o. */
    private static Matrix4f frame(Vector3f o, Vector3f a, Vector3f b, Vector3f c) {
        return new Matrix4f(b.x, b.y, b.z, 0, -a.x, -a.y, -a.z, 0, c.x, c.y, c.z, 0, o.x, o.y, o.z, 1);
    }

    /** The model space matrices of the bones for the state of the entity at this frame. */
    private static Matrix4f[] pose(Rig r, EntityPoweredSuit e, float pt, float headRel) {
        Matrix4f[] w = new Matrix4f[r.model.names.length];
        float t = e.age + pt;
        float phi = e.limbAnimator.getPos(pt) * 0.6f;
        float sp = Math.min(1, e.limbAnimator.getSpeed(pt) * 1.8f);
        float aim = MathHelper.lerp(pt, e.prevAimAnim, e.aimAnim);
        float pitch = (float) Math.toRadians(MathHelper.lerp(pt, e.prevGunPitch, e.gunPitch));
        float reload = e.reloadAnim < 0 ? -1 :
                MathHelper.lerp(pt, e.prevReloadAnim < 0 ? e.reloadAnim : e.prevReloadAnim, e.reloadAnim);
        float rc = Math.min(1.3f, Math.max(0, e.recoilTicks - pt) / 6f + Math.max(0, e.blankTicks - pt) / 10f * 1.3f);
        float air = MathHelper.lerp(pt, e.prevAirAnim, e.airAnim), tuck = MathHelper.lerp(pt, e.prevTuckAnim, e.tuckAnim);
        float sinceLanding = 1 - Math.max(0, e.landTicks - pt) / 8f;
        float land = e.landTicks <= 0 ? 0 : sinceLanding < 0.2f ? sinceLanding / 0.2f : 1 - smooth((sinceLanding - 0.2f) / 0.8f);
        float death = e.deathTime > 0 ? Math.min(1, (e.deathTime - 1 + pt) / 20f) : 0;
        float brace = Math.max(0, e.blankTicks - pt) / 10f;
        float hurt = e.hurtTime > 0 ? Math.max(0, e.hurtTime - pt) / 10f : 0;
        float kneel = smooth(death * 20 / 8), fall = smooth((death * 20 - 6) / 12);
        // reloading: the gun to the shoulder, the drawer out and back, the gun back; the left hand lets go
        float uRel = 0, drawer = 0;
        boolean leftFree = death > 0;
        if (reload >= 0) {
            uRel = reload < 40 ? smooth(reload / 10) : 1 - smooth((reload - 40) / 10);
            drawer = smooth((reload - 10) / 6) * (1 - smooth((reload - 32) / 6));
            leftFree |= reload > 3 && reload < 46;
        }
        float sinPhi = MathHelper.sin(phi);

        // ---- the body
        float bob = (0.03f * MathHelper.cos(2 * phi) - 0.02f) * sp * (1 - air) - 0.22f * land - 0.5f * kneel - 0.06f * brace;
        Matrix4f root = new Matrix4f().translate(0, bob, 0);
        if (fall > 0) { // it falls on its back
            root = new Matrix4f().translate(0, 0.12f, -0.25f).rotateX(-fall * MathHelper.PI / 2 * 0.95f)
                    .translate(0, -0.12f, 0.25f).mul(root);
        }
        w[r.root] = root;
        w[r.pelvis] = new Matrix4f(root).translate(r.model.pivots[r.pelvis]).rotateZ(0.035f * sinPhi * sp);
        float twist = TWIST * aim * (1 - uRel) - 0.06f * sinPhi * sp;
        float lean = 0.02f * MathHelper.sin(t * 0.08f) + 0.15f * land - 0.07f * rc + 0.12f * brace + 0.3f * kneel - 0.12f * hurt;
        w[r.torso] = new Matrix4f(w[r.pelvis]).translate(r.rel(r.torso, r.pelvis)).rotateY(twist).rotateX(lean);
        Matrix4f body = new Matrix4f(w[r.torso]).rotateY(-twist); // the torso's frame, its twist undone
        w[r.head] = new Matrix4f(w[r.torso]).translate(r.rel(r.head, r.torso))
                .rotateY((float) Math.toRadians(-headRel) - twist).rotateX(pitch * 0.25f);
        w[r.backpack] = new Matrix4f(w[r.torso]).translate(r.rel(r.backpack, r.torso));
        w[r.hatch] = new Matrix4f(w[r.backpack]).translate(r.rel(r.hatch, r.backpack)).translate(-0.22f * drawer, 0, 0);

        // ---- the legs
        for (int i = 0; i < 2; ++i) {
            int s = i == 0 ? -1 : 1;
            float ph = phi + (s < 0 ? 0 : MathHelper.PI);
            float hip = -MathHelper.sin(ph) * 0.5f * sp;
            float knee = 0.06f + 0.85f * Math.max(0, MathHelper.cos(ph)) * sp;
            float ankle = -(hip + knee) * 0.85f;
            float aHip = -0.8f * tuck - 0.25f * (1 - tuck), aKnee = 1.3f * tuck + 0.35f * (1 - tuck), aAnkle = -0.4f * tuck;
            hip += (aHip - hip) * air;
            knee += (aKnee - knee) * air;
            ankle += (aAnkle - ankle) * air;
            hip += -0.5f * land - 1.4f * kneel - 0.12f * brace;
            knee += land + 2.2f * kneel + 0.25f * brace;
            ankle += -0.5f * land - 0.6f * kneel - 0.12f * brace;
            float abd = 0.12f * s * brace + 0.04f * s * air;
            w[r.thigh[i]] = new Matrix4f(w[r.pelvis]).translate(r.rel(r.thigh[i], r.pelvis)).rotateZ(abd).rotateX(hip);
            w[r.shin[i]] = new Matrix4f(w[r.thigh[i]]).translate(r.rel(r.shin[i], r.thigh[i])).rotateX(knee);
            w[r.foot[i]] = new Matrix4f(w[r.shin[i]]).translate(r.rel(r.foot[i], r.shin[i])).rotateX(ankle);
        }

        // ---- the gun: lowered / aimed, then over the shoulder to reload; the recoil kicks it up and back
        Vector3f pos = new Vector3f(LOW_POS).lerp(AIM_POS, aim);
        Quaternionf rot = new Quaternionf(LOW_ROT).nlerp(new Quaternionf().rotateX(pitch), aim);
        pos.lerp(REL_POS, uRel);
        rot.nlerp(REL_ROT, uRel);
        rot.rotateX(-0.35f * rc);
        pos.sub(rot.transform(new Vector3f(0, 0, 0.08f * rc)));
        w[r.gun] = new Matrix4f(body).translate(pos).rotate(rot);
        w[r.drum] = new Matrix4f(w[r.gun]).translate(r.rel(r.drum, r.gun))
                .rotateZ((float) Math.toRadians(MathHelper.lerp(pt, e.prevDrumAngle, e.drumAngle)));

        // ---- the arms: on the grip (right) and under the frame (left), or hanging when it lets go
        Matrix3f gunR = w[r.gun].get3x3(new Matrix3f()), bodyR = body.get3x3(new Matrix3f());
        for (int i = 0; i < 2; ++i) {
            Vector3f sh = w[r.torso].transformPosition(r.rel(r.upperarm[i], r.torso), new Vector3f());
            Vector3f target, down, front = gunR.transform(new Vector3f(0, 0, 1)), pole;
            if (i == 0) {
                target = w[r.gun].transformPosition(RIGHT_GRIP, new Vector3f());
                down = gunR.transform(GRIP_AXIS, new Vector3f());
                pole = bodyR.transform(new Vector3f(-0.8f, -0.5f, -0.2f).mul(1 - uRel).add(-0.4f * uRel, 0.1f * uRel, uRel).normalize());
            } else if (!leftFree) {
                target = w[r.gun].transformPosition(LEFT_GRIP, new Vector3f());
                down = gunR.transform(LEFT_FINGERS, new Vector3f());
                pole = bodyR.transform(new Vector3f(0.5f, -0.8f, 0).normalize());
            } else {
                target = bodyR.transform(new Vector3f(0.1f, -0.8f, 0.12f + 0.15f * sinPhi * sp)).add(sh);
                down = bodyR.transform(new Vector3f(0, -1, 0));
                front = bodyR.transform(new Vector3f(0, 0, 1));
                pole = bodyR.transform(new Vector3f(0.3f, 0, -1));
            }
            float dist = target.distance(sh);
            if (dist > 0.78f) { // the shoulder follows the reach a little
                sh.add(new Vector3f(target).sub(sh).normalize().mul(Math.min(0.09f, dist - 0.78f)));
            }
            // two bone IK: the elbow toward the pole
            Vector3f dvec = new Vector3f(target).sub(sh);
            float d = MathHelper.clamp(dvec.length(), 0.05f, r.l1 + r.l2 - 1e-3f);
            Vector3f dir = dvec.lengthSquared() > 1e-12f ? dvec.normalize() : new Vector3f(0, -1, 0);
            float cosA = (r.l1 * r.l1 + d * d - r.l2 * r.l2) / (2 * r.l1 * d);
            float alpha = (float) Math.acos(MathHelper.clamp(cosA, -1, 1));
            Vector3f pp = new Vector3f(pole).sub(new Vector3f(dir).mul(dir.dot(pole)));
            if (pp.lengthSquared() < 1e-12f) {
                pp = new Vector3f(dir).cross(1, 0, 0);
            }
            pp.normalize();
            Vector3f elbow = new Vector3f(sh).add(new Vector3f(dir).mul(r.l1 * MathHelper.cos(alpha)))
                    .add(new Vector3f(pp).mul(r.l1 * MathHelper.sin(alpha)));
            Vector3f wrist = new Vector3f(sh).add(new Vector3f(dir).mul(d));
            Vector3f a1 = new Vector3f(elbow).sub(sh).normalize(), f = new Vector3f(wrist).sub(elbow).normalize();
            Vector3f c1 = new Vector3f(f).sub(new Vector3f(a1).mul(a1.dot(f)));
            if (c1.lengthSquared() < 1e-12f) {
                c1 = new Vector3f(a1).cross(bodyR.transform(new Vector3f(1, 0, 0)));
            }
            c1.normalize();
            Vector3f b1 = new Vector3f(c1).cross(a1);
            w[r.upperarm[i]] = frame(sh, a1, b1, c1);
            w[r.forearm[i]] = frame(elbow, f, b1, new Vector3f(f).cross(b1).normalize());
            Vector3f ah = down.normalize();
            Vector3f ch = new Vector3f(front).sub(new Vector3f(ah).mul(ah.dot(front))).normalize();
            w[r.hand[i]] = frame(wrist, ah, new Vector3f(ch).cross(ah), ch);
        }
        return w;
    }

    /** The bones of the model, and the lengths of its arms. */
    private static final class Rig {
        final BoneModel model;
        final int root, pelvis, torso, head, backpack, hatch, gun, drum;
        final int[] upperarm = new int[2], forearm = new int[2], hand = new int[2], thigh = new int[2], shin = new int[2],
                foot = new int[2];
        final float l1, l2;

        Rig(BoneModel m) {
            model = m;
            root = m.bone("root");
            pelvis = m.bone("pelvis");
            torso = m.bone("torso");
            head = m.bone("head");
            backpack = m.bone("backpack");
            hatch = m.bone("hatch");
            gun = m.bone("gun");
            drum = m.bone("drum");
            String[] sides = { "r", "l" };
            for (int i = 0; i < 2; ++i) {
                upperarm[i] = m.bone("upperarm_" + sides[i]);
                forearm[i] = m.bone("forearm_" + sides[i]);
                hand[i] = m.bone("hand_" + sides[i]);
                thigh[i] = m.bone("thigh_" + sides[i]);
                shin[i] = m.bone("shin_" + sides[i]);
                foot[i] = m.bone("foot_" + sides[i]);
            }
            l1 = m.pivots[upperarm[0]].distance(m.pivots[forearm[0]]);
            l2 = m.pivots[forearm[0]].distance(m.pivots[hand[0]]);
        }

        /** The pivot of a relative to the pivot of b. */
        Vector3f rel(int a, int b) {
            return new Vector3f(model.pivots[a]).sub(model.pivots[b]);
        }
    }

}
