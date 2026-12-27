package cn.academy.enemy.esper.client;

import cn.academy.Resources;
import cn.academy.enemy.esper.EntityRogueEsper;
import cn.academy.enemy.esper.EsperPose;
import cn.academy.enemy.esper.EsperPower;
import cn.academy.enemy.esper.EsperPowers;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a rogue esper (client only): the player model with his skin (12 delinquents, boys and girls, the girls on a model
 * of their own: EsperGirlModel; a gang leader for each power), his hands in his pockets out of a fight (sometimes his
 * power's trick: a lighter, a floating pebble), the poses of his power's attacks (EsperPose, blended into each other), what
 * glows in his hands (his power's HandGlow: the fireball growing in his palm, the leader's flaming fists...), what hangs
 * from his waist (EsperCloth: a leader's coat tails, the sukeban's skirt). Skins: tools/esper/esper_skins.py.
 */
public class RogueEsperRender extends MobEntityRenderer<EntityRogueEsper, RogueEsperRender.Model> {

    private static final Identifier[] TEXTURES = new Identifier[EntityRogueEsper.SKINS];
    private static final Map<EsperPower, Identifier> LEADERS = new HashMap<>();

    static {
        for (int i = 0; i < TEXTURES.length; ++i) {
            TEXTURES[i] = Resources.getTexture("entities/rogue_esper_" + i);
        }
        for (EsperPower p : EsperPowers.all()) {
            LEADERS.put(p, Resources.getTexture("entities/rogue_esper_leader_" + p.id));
        }
    }

    /** A soft round glow, white in its heart and black at its edge (drawn additively, tinted): tools/esper/esper_fx.py. */
    public static final Identifier GLOW = Resources.getTexture("entities/esper_fireball");

    private final Model boy;
    private final Model[] girls = new Model[EntityRogueEsper.SKINS - EntityRogueEsper.GIRLS];

    public RogueEsperRender(EntityRendererFactory.Context ctx) {
        super(ctx, new Model(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f);
        boy = model;
        for (int i = 0; i < girls.length; ++i) {
            girls[i] = new EsperGirlModel(i);
        }
        addFeature(new ClothFeature(this));
        addFeature(new GlowFeature(this, ctx.getRenderDispatcher()));
    }

    @Override
    public Identifier getTexture(EntityRogueEsper e) {
        return e.isLeader() ? LEADERS.get(e.getPower()) : TEXTURES[e.getSkin()];
    }

    @Override
    public void render(EntityRogueEsper e, float yaw, float delta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        model = e.isGirl() ? girls[e.getSkin() - EntityRogueEsper.GIRLS] : boy;
        super.render(e, yaw, delta, ms, vcp, light);
        float trick = (MathHelper.lerp(delta, e.clientPrevTrickPose, e.clientTrickPose) - 0.6f) / 0.4f;
        if (trick > 0.02f && e.getPower().playsWithPebble() && e.clientPebble != null && e.clientRightHand != null
                && !e.isInvisible()) {   // out of a fight, a bit of the ground floats over his palm
            float t = e.age + delta, s = e.getScale();
            Vec3d h = e.clientRightHand.subtract(e.getLerpedPos(delta));
            pebble(e, h.x, h.y + (0.2 + 0.03 * MathHelper.sin(t * 0.15f)) * s, h.z, 0.13f * trick * s, t * 0.08f, ms, vcp,
                    light);
        }
    }

    /** A little block, its center at a point relative to his feet, size blocks wide, in the light of his power. */
    private void pebble(EntityRogueEsper e, double x, double y, double z, float size, float turn, MatrixStack ms,
                        VertexConsumerProvider vcp, int light) {
        ms.push();
        ms.translate(x, y, z);
        glow(ms, vcp.getBuffer(RenderLayer.getEyes(GLOW)), dispatcher.getRotation(), size * 0.7f, e.getPower().color(),
                e.getPower().color(), turn * 10, 0.45f);
        ms.multiply(new Quaternionf().rotationXYZ(0.5f, turn, 0.3f));
        ms.scale(size, size, size);
        LiftedBlockRender.block(e.clientPebble, e.getWorld(), e.getBlockPos(), ms, vcp, light);
        ms.pop();
    }

    // ---- The glow of a power, also drawn by the fireballs, the lifted blocks

    /** A ball of light facing the camera, at the origin of ms: a wide halo, a halo, a bright heart, flickering. */
    public static void glow(MatrixStack ms, VertexConsumer vc, Quaternionf camera, float size, int color, int core, float t,
                            float bright) {
        ms.push();
        ms.multiply(camera);
        MatrixStack.Entry en = ms.peek();
        float flick = 1 + 0.07f * MathHelper.sin(t * 1.9f) + 0.04f * MathHelper.sin(t * 5.3f);
        disc(en, vc, size * 2.1f * flick, t * 0.05f, color, 0.45f * bright);
        disc(en, vc, size * 1.2f * flick, -t * 0.09f, color, 0.85f * bright);
        disc(en, vc, size * 0.62f * (2 - flick), t * 0.15f, core, bright);
        ms.pop();
    }

    /** A square of the glow texture of half size r, turned by rot, tinted (additive: the color is the light). */
    private static void disc(MatrixStack.Entry en, VertexConsumer vc, float r, float rot, int color, float k) {
        int cr = (int) (((color >> 16) & 255) * k), cg = (int) (((color >> 8) & 255) * k), cb = (int) ((color & 255) * k);
        float c = MathHelper.cos(rot) * r, s = MathHelper.sin(rot) * r;
        float[][] p = { { -c + s, -s - c }, { c + s, s - c }, { c - s, s + c }, { -c - s, -s + c } };
        float[][] uv = { { 0, 1 }, { 1, 1 }, { 1, 0 }, { 0, 0 } };
        for (int pass = 0; pass < 2; ++pass) {   // both windings: the layer culls the one seen from behind
            for (int i = 0; i < 4; ++i) {
                int j = pass == 0 ? i : 3 - i;
                vc.vertex(en, p[j][0], p[j][1], 0).color(cr, cg, cb, 255).texture(uv[j][0], uv[j][1])
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                        .normal(en, 0, 0, 1);
            }
        }
    }

    // ---- The model and its poses

    public static class Model extends PlayerEntityModel<EntityRogueEsper> {

        private static final float PI = (float) Math.PI, HALF_PI = PI / 2, RAD = PI / 180;
        /** The angles posed: the right arm (pitch, yaw, roll), the left arm (pitch, yaw, roll), the head's pitch. */
        private static final int RP = 0, RY = 1, RR = 2, LP = 3, LY = 4, LR = 5, HP = 6, N = 7;
        /** The arms raised wide (the right one's pitch and roll). */
        private static final float WIDE_P = -2.6f, WIDE_R = -0.5f;

        private final float[] base = new float[N], target = new float[N], from = new float[N], scratch = new float[N];
        private final float[] jet = new float[2];
        /** The middle of his hands across his arms, outward from his shoulders (pixels). */
        private final float hand;

        public Model(ModelPart root, boolean slim) {
            super(root, slim);
            hand = slim ? 0.5f : 1;
        }

        @Override
        public void setAngles(EntityRogueEsper e, float limbAngle, float limbDistance, float age, float headYaw,
                              float headPitch) {
            super.setAngles(e, limbAngle, limbDistance, age, headYaw, headPitch);
            float delta = MathHelper.clamp(age - e.age, 0, 1);
            read(base);
            // out of a fight: the hands in the pockets, the head a little down; sometimes his power's trick
            float pocket = MathHelper.lerp(delta, e.clientPrevPocket, e.clientPocket);
            if (pocket > 0.001f) {
                pocket(base, scratch);
                mix(base, scratch, pocket);
            }
            float trick = MathHelper.lerp(delta, e.clientPrevTrickPose, e.clientTrickPose);
            if (trick > 0.001f) {
                trick(base, scratch);
                mix(base, scratch, trick);
            }
            EsperPower power = e.getPower();
            float yaw = headYaw * RAD, pitch = headPitch * RAD;
            jetAim(e, delta, yaw, pitch);
            if (e.clientAction != 0) {
                pose(power.pose(e.clientAction), e.clientActionTicks + delta, power.duration(e, e.clientAction), yaw, pitch,
                        base, target);
            } else {
                System.arraycopy(base, 0, target, 0, N);
            }
            float b = (e.clientSinceChange + delta) / EntityRogueEsper.POSE_BLEND;
            if (b < 1) {   // the previous pose fades into this one
                if (e.clientLastAction != 0) {
                    pose(power.pose(e.clientLastAction), e.clientLastTicks, power.duration(e, e.clientLastAction), yaw,
                            pitch, base, from);
                } else {
                    System.arraycopy(base, 0, from, 0, N);
                }
                mix(from, target, smooth(b));
                System.arraycopy(from, 0, target, 0, N);
            }
            write(target);
            if (!riding && EsperCloth.wears(e)) {   // shorter steps in a long coat, a long skirt (the cloth follows the legs)
                rightLeg.pitch *= EsperCloth.STEP;
                leftLeg.pitch *= EsperCloth.STEP;
                rightPants.copyTransform(rightLeg);
                leftPants.copyTransform(leftLeg);
            }
            hat.copyTransform(head);
            leftSleeve.copyTransform(leftArm);
            rightSleeve.copyTransform(rightArm);
        }

        private void read(float[] a) {
            a[RP] = rightArm.pitch;
            a[RY] = rightArm.yaw;
            a[RR] = rightArm.roll;
            a[LP] = leftArm.pitch;
            a[LY] = leftArm.yaw;
            a[LR] = leftArm.roll;
            a[HP] = head.pitch;
        }

        private void write(float[] a) {
            rightArm.pitch = a[RP];
            rightArm.yaw = a[RY];
            rightArm.roll = a[RR];
            leftArm.pitch = a[LP];
            leftArm.yaw = a[LY];
            leftArm.roll = a[LR];
            head.pitch = a[HP];
        }

        /** a moved toward b by k (in place). */
        private static void mix(float[] a, float[] b, float k) {
            for (int i = 0; i < N; ++i) {
                a[i] = MathHelper.lerp(k, a[i], b[i]);
            }
        }

        private static float smooth(float x) {
            x = MathHelper.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }

        private static void set(float[] o, int i, float a, float b, float k) {
            o[i] = MathHelper.lerp(k, a, b);
        }

        /** Hands in the pockets: the arms down along the body, the hands slipped in, barely swinging; the head down. */
        private static void pocket(float[] b, float[] o) {
            System.arraycopy(b, 0, o, 0, N);
            o[RP] = b[RP] * 0.2f - 0.1f;
            o[RY] = 0;
            o[RR] = -0.09f;
            o[LP] = b[LP] * 0.2f - 0.1f;
            o[LY] = 0;
            o[LR] = 0.09f;
            o[HP] = b[HP] + 0.12f;
        }

        /** His trick: the right hand in front of his chest, the head bent over the little flame, the pebble... */
        private static void trick(float[] b, float[] o) {
            System.arraycopy(b, 0, o, 0, N);
            o[RP] = -1.1f;
            o[RY] = -0.42f;
            o[RR] = 0;
            o[HP] = Math.max(b[HP], 0.45f);
        }

        /** Where a jet is aimed, relative to his body (yaw, pitch in radians): the synced aim, or where he looks. */
        private void jetAim(EntityRogueEsper e, float delta, float yaw, float pitch) {
            Vec3d a = e.getAim();
            if (a.lengthSquared() < 0.5) {
                jet[0] = MathHelper.clamp(yaw, -1.1f, 1.1f);
                jet[1] = pitch;
                return;
            }
            float body = MathHelper.lerpAngleDegrees(delta, e.prevBodyYaw, e.bodyYaw);
            float ay = (float) Math.toDegrees(Math.atan2(-a.x, a.z));
            jet[0] = MathHelper.clamp(MathHelper.wrapDegrees(ay - body) * RAD, -1.1f, 1.1f);
            jet[1] = (float) -Math.asin(MathHelper.clamp(a.y, -1, 1));
        }

        /** The angles of a pose at t ticks of an action lasting dur ticks (b: the walk, for what the pose leaves). */
        private void pose(EsperPose p, float t, int dur, float yaw, float pitch, float[] b, float[] o) {
            System.arraycopy(b, 0, o, 0, N);
            float aimP = -HALF_PI + pitch, aimY = MathHelper.clamp(yaw, -1.1f, 1.1f);
            switch (p) {
                case CHARGE -> {   // palm up in front of him, then wound up over his head
                    float k = smooth((MathHelper.clamp(t / dur, 0, 1) - 0.6f) / 0.4f);
                    set(o, RP, -1.15f, -2.85f, k);
                    set(o, RY, -0.3f, 0.15f, k);
                    o[RR] = 0.1f;
                }
                case THROW -> {   // swung forward at the target, the left arm thrown back
                    float k = smooth(t / 3);
                    set(o, RP, -2.85f, aimP - 0.1f, k);
                    set(o, RY, 0.15f, aimY * 0.8f, k);
                    set(o, RR, 0.1f, 0, k);
                    o[LP] = MathHelper.lerp(k * (1 - smooth((t - 3) / 3)), b[LP], 0.55f);
                }
                case CHANNEL -> {
                    float jp = -HALF_PI + jet[1], jy = jet[0], shake = t > 6 ? MathHelper.sin(t * 2.7f) * 0.03f : 0;
                    if (t < 4) {   // the arm drawn back
                        float k = smooth(t / 4);
                        set(o, RP, b[RP], -0.4f, k);
                        set(o, RY, b[RY], 0.5f, k);
                        set(o, RR, b[RR], 0.15f, k);
                    } else {   // thrust at the target, the left hand on its wrist
                        float k = smooth((t - 4) / 2);
                        set(o, RP, -0.4f, jp + shake, k);
                        set(o, RY, 0.5f, jy, k);
                        set(o, RR, 0.15f, 0, k);
                        set(o, LP, b[LP], jp + 0.18f + shake, k);
                        set(o, LY, b[LY], jy + 0.62f, k);
                        set(o, LR, b[LR], 0, k);
                    }
                }
                case CHARGE_BOTH -> {   // both hands together over his head, trembling more and more
                    float k = smooth(t / 5), shake = MathHelper.sin(t * 3.1f) * 0.025f * MathHelper.clamp(t / dur, 0, 1);
                    set(o, RP, b[RP], -2.8f + shake, k);
                    set(o, RY, b[RY], 0, k);
                    set(o, RR, b[RR], 0.34f, k);
                    set(o, LP, b[LP], -2.8f - shake, k);
                    set(o, LY, b[LY], 0, k);
                    set(o, LR, b[LR], -0.34f, k);
                }
                case THROW_BOTH -> {
                    float k = smooth(t / 3);
                    set(o, RP, -2.8f, aimP, k);
                    set(o, RY, 0, aimY - 0.15f, k);
                    set(o, RR, 0.34f, 0, k);
                    set(o, LP, -2.8f, aimP, k);
                    set(o, LY, 0, aimY + 0.15f, k);
                    set(o, LR, -0.34f, 0, k);
                }
                case SWEEP -> {   // the right arm across his body, then swept out to his right
                    float k1 = smooth(t / 4), k2 = smooth((t - 4) / 4);
                    o[RP] = MathHelper.lerp(k1, b[RP], -HALF_PI + 0.1f);
                    o[RY] = MathHelper.lerp(k1, b[RY], -0.9f) + 2 * k2;
                    o[RR] = MathHelper.lerp(k1, b[RR], 0);
                    o[LP] = MathHelper.lerp(k1, b[LP], 0.35f);
                    o[LR] = MathHelper.lerp(k1, b[LR], -0.2f);
                }
                case BLAST -> {   // the arms thrown down and back, the palms to the ground
                    float k = smooth(t / 3);
                    set(o, RP, b[RP], 0.45f, k);
                    set(o, RY, b[RY], 0, k);
                    set(o, RR, b[RR], 0.8f, k);
                    set(o, LP, b[LP], 0.45f, k);
                    set(o, LY, b[LY], 0, k);
                    set(o, LR, b[LR], -0.8f, k);
                }
                case LIFT -> {   // the palm held out to the ground, then raised over his head with what it lifts
                    float k = smooth(t / 4), up = smooth((t / dur - 0.2f) / 0.6f);
                    o[RP] = MathHelper.lerp(up, MathHelper.lerp(k, b[RP], -0.7f), -2.8f);
                    set(o, RY, b[RY], 0.05f, k);
                    set(o, RR, b[RR], 0.1f, k);
                    set(o, LP, b[LP], 0.3f, k);
                    set(o, LR, b[LR], -0.3f, k);
                }
                case LIFT_BOTH -> {   // the arms spread low, then raised wide, trembling with the weight
                    float k = smooth(t / 4), up = smooth((t / dur - 0.2f) / 0.6f), shake = MathHelper.sin(t * 3.1f) * 0.025f * up;
                    o[RP] = MathHelper.lerp(up, MathHelper.lerp(k, b[RP], -0.45f), WIDE_P) + shake;
                    o[RY] = MathHelper.lerp(k, b[RY], 0);
                    o[RR] = MathHelper.lerp(up, MathHelper.lerp(k, b[RR], 0.6f), WIDE_R);
                    o[LP] = MathHelper.lerp(up, MathHelper.lerp(k, b[LP], -0.45f), WIDE_P) - shake;
                    o[LY] = MathHelper.lerp(k, b[LY], 0);
                    o[LR] = MathHelper.lerp(up, MathHelper.lerp(k, b[LR], -0.6f), -WIDE_R);
                }
                case BARRAGE -> {   // the right, the left, the right, the left: each swings at the target, then goes back up
                    float step = dur / 4f;
                    int n = Math.min(3, (int) (t / step));
                    float s = t / step - n, down = smooth(s / 0.6f), back = 1 - smooth(s);
                    float r = n % 2 == 0 ? down : back, l = n % 2 == 1 ? down : n == 0 ? 0 : back;
                    set(o, RP, WIDE_P, aimP - 0.1f, r);
                    set(o, RY, 0, aimY * 0.8f, r);
                    set(o, RR, WIDE_R, 0, r);
                    set(o, LP, WIDE_P, aimP - 0.1f, l);
                    set(o, LY, 0, aimY * 0.8f, l);
                    set(o, LR, -WIDE_R, 0, l);
                }
                case PUSH -> {   // both palms drawn back, then thrust at the target
                    float k = smooth(t / 4), out = smooth((t - 4) / 2);
                    o[RP] = MathHelper.lerp(out, MathHelper.lerp(k, b[RP], 0.6f), aimP);
                    o[RY] = MathHelper.lerp(out, MathHelper.lerp(k, b[RY], 0), aimY - 0.12f);
                    o[RR] = MathHelper.lerp(out, MathHelper.lerp(k, b[RR], 0.3f), 0);
                    o[LP] = MathHelper.lerp(out, MathHelper.lerp(k, b[LP], 0.6f), aimP);
                    o[LY] = MathHelper.lerp(out, MathHelper.lerp(k, b[LY], 0), aimY + 0.12f);
                    o[LR] = MathHelper.lerp(out, MathHelper.lerp(k, b[LR], -0.3f), 0);
                }
                case GRIP -> {   // the right arm follows his catch, trembling; the left one out, for balance
                    float k = smooth(t / 4), shake = MathHelper.sin(t * 2.9f) * 0.03f * k;
                    set(o, RP, b[RP], -HALF_PI + jet[1] + shake, k);
                    set(o, RY, b[RY], jet[0], k);
                    set(o, RR, b[RR], 0, k);
                    set(o, LP, b[LP], -0.3f, k);
                    set(o, LR, b[LR], -0.6f, k);
                }
                case SLAM -> {   // raised a little more, then brought down hard
                    float k = smooth((t - 1) / 2);
                    set(o, RP, -HALF_PI + jet[1] - 0.5f, -0.3f, k);
                    set(o, RY, jet[0], 0, k);
                    set(o, RR, 0, 0.1f, k);
                    set(o, LP, -0.3f, 0.4f, k);
                    set(o, LR, -0.6f, -0.2f, k);
                }
                case STAGGER -> {   // his hands to his head, bent over
                    float k = smooth(t / 3) * (1 - smooth((t - dur + 4) / 4));
                    set(o, RP, b[RP], -2.4f, k);
                    set(o, RY, b[RY], -0.4f, k);
                    set(o, RR, b[RR], 0, k);
                    set(o, LP, b[LP], -2.4f, k);
                    set(o, LY, b[LY], 0.4f, k);
                    set(o, LR, b[LR], 0, k);
                    set(o, HP, b[HP], 0.5f, k);
                }
                default -> {
                }
            }
        }

    }

    // ---- What hangs from his waist

    /** A leader's coat tails, the sukeban's skirt (EsperCloth), in their vertices' colors. */
    static class ClothFeature extends FeatureRenderer<EntityRogueEsper, Model> {

        private static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");

        ClothFeature(FeatureRendererContext<EntityRogueEsper, Model> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, EntityRogueEsper e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            if (e.isInvisible() || !EsperCloth.wears(e)) {
                return;
            }
            Model m = getContextModel();
            float speed = MathHelper.lerp(tickDelta, e.clientPrevClothSpeed, e.clientClothSpeed);
            ms.push();
            m.body.rotate(ms);
            new EsperCloth(m, animationProgress, speed).draw(ms.peek(), vcp.getBuffer(RenderLayer.getEntityCutout(SOLID)), light,
                    LivingEntityRenderer.getOverlay(e, 0), EsperCloth.coat(e));
            ms.pop();
        }

    }

    // ---- What glows in his hands

    /** What glows in his hands (his power's HandGlow), and where his hands are (for his power's particles). */
    static class GlowFeature extends FeatureRenderer<EntityRogueEsper, Model> {

        private final EntityRenderDispatcher dispatcher;

        GlowFeature(FeatureRendererContext<EntityRogueEsper, Model> ctx, EntityRenderDispatcher dispatcher) {
            super(ctx);
            this.dispatcher = dispatcher;
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, EntityRogueEsper e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            Model m = getContextModel();
            // the fingertips (the arms reach 10 pixels below the shoulder), relative to the camera
            Vector3f r = at(ms, m.rightArm, -m.hand, 11, 0), l = at(ms, m.leftArm, m.hand, 11, 0);
            float scale = e.getScale();
            Vector3f mid = new Vector3f(r).add(l).mul(0.5f).add(0, 0.12f * scale, 0);
            Vec3d cam = dispatcher.camera.getPos();
            e.clientRightHand = cam.add(r.x, r.y, r.z);
            e.clientLeftHand = cam.add(l.x, l.y, l.z);
            e.clientBetweenHands = cam.add(mid.x, mid.y, mid.z);
            e.clientHandAge = e.age;
            EsperPower.HandGlow g = e.getPower().handGlow(e, e.clientAction, e.clientActionTicks + tickDelta);
            if (g == null) {
                return;
            }
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(GLOW));
            float t = animationProgress;
            if (g.right() > 0) {
                draw(ms, vc, r, g.right() * scale, g.color(), g.core(), t);
            }
            if (g.left() > 0) {
                draw(ms, vc, l, g.left() * scale, g.color(), g.core(), t + 7);
            }
            if (g.between() > 0) {
                draw(ms, vc, mid, g.between() * scale, g.color(), g.core(), t + 3);
            }
        }

        private void draw(MatrixStack ms, VertexConsumer vc, Vector3f at, float size, int color, int core, float t) {
            ms.push();
            ms.loadIdentity();
            ms.translate(at.x, at.y, at.z);
            glow(ms, vc, dispatcher.getRotation(), size, color, core, t, 1);
            ms.pop();
        }

        /** A point of a model part (its pixels), relative to the camera. */
        private static Vector3f at(MatrixStack ms, ModelPart part, float x, float y, float z) {
            ms.push();
            part.rotate(ms);
            Vector4f v = ms.peek().getPositionMatrix().transform(new Vector4f(x / 16f, y / 16f, z / 16f, 1));
            ms.pop();
            return new Vector3f(v.x, v.y, v.z);
        }

    }

}
