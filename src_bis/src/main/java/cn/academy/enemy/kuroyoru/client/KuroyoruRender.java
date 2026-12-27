package cn.academy.enemy.kuroyoru.client;

import cn.academy.Resources;
import cn.academy.client.render.util.ClothMesh;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.cyborg.client.CyborgArmRender;
import cn.academy.enemy.client.BoneModel;
import cn.academy.enemy.client.HairLocks;
import cn.academy.enemy.client.HairLocks.Lock;
import cn.academy.enemy.client.HairLocks.Seg;
import cn.academy.enemy.client.PlayerAnimations;
import cn.academy.enemy.kuroyoru.ArmPoses;
import cn.academy.enemy.kuroyoru.ArmState;
import cn.academy.enemy.kuroyoru.EntityKuroyoru;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Kuroyoru Umidori (client only): the slim player model at the size of a girl of twelve, her head a little bigger, animated by
 * keyframes (PlayerAnimations, assets/academy/animations/kuroyoru.json); her long locks (HairLocks), her hooded coat
 * (KuroyoruCoat), the inflatable dolphin under her left arm; then, the coat gone, her long hair, the steel plates on her flanks
 * and the sixteen arms that come out of them (ArmState, CyborgArmRender). Previewed by tools/kuroyoru.
 */
public class KuroyoruRender extends MobEntityRenderer<EntityKuroyoru, KuroyoruRender.Model> {

    static final Identifier TEXTURE = Resources.getTexture("entities/kuroyoru_umidori");
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    /** Her size, how much bigger her head is. */
    static final float SIZE = 0.82f * 0.9375f, HEAD = 1.08f;

    /** The dolphin and the plates of her flanks: models/entity/kuroyoru.bin and its baked texture (tools/kuroyoru/props.py). */
    static final Identifier PROPS = Resources.getTexture("entities/kuroyoru_props");
    private static final RenderLayer BODY = RenderLayer.of("academy_kuroyoru_props", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 16, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(PROPS, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    private static final float[] ONE = { 1, 1, 1 };
    private static final float[][] WHITE = { ONE, ONE, ONE, ONE, ONE, ONE, ONE };

    private final CyborgArmRender.Arm arm = new CyborgArmRender.Arm();
    private final float[] values = new float[ArmState.SIZE];

    public KuroyoruRender(EntityRendererFactory.Context ctx) {
        super(ctx, new Model(), 0.35f);
        addFeature(new CoatFeature(this));
        SmoothTexture.register(PROPS, CyborgArmRender.TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public Identifier getTexture(EntityKuroyoru e) {
        return TEXTURE;
    }

    @Override
    protected void scale(EntityKuroyoru e, MatrixStack ms, float tickDelta) {
        ms.scale(SIZE, SIZE, SIZE);
    }

    /** How far she has turned on herself, her arms stretched (degrees): two turns. */
    private static float spin(EntityKuroyoru e, float tickDelta) {
        if (e.clientAction != EntityKuroyoru.ACT_SPIN) {
            return 0;
        }
        float u = MathHelper.clamp((e.clientActionTicks + tickDelta - EntityKuroyoru.SPIN_GO + 1) /
                (EntityKuroyoru.SPIN_END - EntityKuroyoru.SPIN_GO + 3f), 0, 1);
        return 720 * u * u * (3 - 2 * u);
    }

    @Override
    protected void setupTransforms(EntityKuroyoru e, MatrixStack ms, float animationProgress, float bodyYaw, float tickDelta,
                                   float scale) {
        super.setupTransforms(e, ms, animationProgress, bodyYaw + spin(e, tickDelta), tickDelta, scale);
    }

    @Override
    public boolean shouldRender(EntityKuroyoru e, Frustum frustum, double x, double y, double z) {
        // her arms, her great lance reach far around her
        return e.shouldRender(x, y, z) && frustum.isVisible(e.getVisibilityBoundingBox().expand(e.isPhase2() ? 7 : 2));
    }

    @Override
    public void render(EntityKuroyoru e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        super.render(e, yaw, tickDelta, ms, vcp, light);
        if (e.isInvisible()) {
            return;
        }
        float t = e.age + tickDelta, at = e.clientActionTicks + tickDelta;
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, e.prevBodyYaw, e.bodyYaw);
        int overlay = LivingEntityRenderer.getOverlay(e, 0);
        boolean near = dispatcher.getSquaredDistanceToCamera(e) < 24 * 24;
        ms.push();
        // her space: blocks from her feet, +x her left, +z in front of her
        ms.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(bodyYaw + spin(e, tickDelta)));
        BoneModel props = BoneModel.get("kuroyoru");
        if (props != null) {
            Matrix4f[] w = new Matrix4f[props.names.length];
            if (e.isPhase2()) {
                w[props.bone("ports")] = torso(model.body);
            } else {
                w[props.bone("dolphin")] = dolphin(model.leftArm);
            }
            props.draw(ms, w, vcp.getBuffer(BODY), WHITE, m -> true, true, near, light, overlay);
        }
        if (e.arms.visible()) {
            drawArms(e, tickDelta, t, ms, vcp, near, light, overlay);
        }
        if (e.clientAction == EntityKuroyoru.ACT_SWEEP && at > 3 && at < 16) {   // the lance that she keeps in her right hand
            Vector3f hand = ClothMesh.onPart(model.rightArm, -0.5f, 10, 0), elbow = ClothMesh.onPart(model.rightArm, -0.5f, 5, 0);
            Vec3d o = new Vec3d(hand.x, 24 - hand.y, -hand.z).multiply(SIZE / 16);
            Vec3d d = new Vec3d(hand.x - elbow.x, elbow.y - hand.y, elbow.z - hand.z).normalize();
            float k = Math.min(1, (at - 3) / 4) * Math.min(1, (16 - at) / 3);
            BomberLanceRender.lance(ms, vcp, o, d, 3.6f * k, 0.12f, t, k, near);
        }
        if (e.clientAction == EntityKuroyoru.ACT_GREAT && at > 5 && at < EntityKuroyoru.GREAT_GO) {   // the great lance grows
            Vec3d d = ArmPoses.toHer(e.getAim(), bodyYaw).subtract(ArmPoses.GREAT).normalize();
            float k = MathHelper.clamp((at - 5) / (EntityKuroyoru.GREAT_LOCK - 5), 0, 1), s = 0.46f * (0.15f + 0.85f * k * (2 - k));
            s *= 1 + 0.05f * MathHelper.sin(t * 2.7f) * k;
            BomberLanceRender.lance(ms, vcp, ArmPoses.GREAT.subtract(d.multiply(s * 4.8)), d, s * 13, s, t * (1 + k), 0.4f + 0.6f * k,
                    true);
        }
        ms.pop();
    }

    private void drawArms(EntityKuroyoru e, float tickDelta, float t, MatrixStack ms, VertexConsumerProvider vcp, boolean near,
                          int light, int overlay) {
        Matrix4f torso = torso(model.body);
        Vector3f root = new Vector3f(), out = new Vector3f();
        for (int i = 0; i < ArmPoses.COUNT; ++i) {
            float grow = e.arms.grow(i, tickDelta);
            if (grow < 0.02f) {
                continue;
            }
            Vec3d r = ArmPoses.root(i), d = ArmPoses.rootDirection(i);
            torso.transformPosition(root.set((float) r.x, (float) r.y, (float) r.z));
            torso.transformDirection(out.set((float) d.x, (float) d.y, (float) d.z));
            e.arms.get(i, tickDelta, values);
            for (int k = 0; k < 3; ++k) {
                arm.root[k] = root.get(k);
                arm.out[k] = out.get(k);
                arm.wrist[k] = MathHelper.lerp(grow, arm.root[k], values[ArmState.WRIST + k]);
                arm.palm[k] = values[ArmState.PALM + k];
                arm.fingers[k] = values[ArmState.FINGERS + k];
                arm.arrival[k] = values[ArmState.ARRIVAL + k];
            }
            arm.length = CyborgArmRender.REST * grow;
            arm.side = ArmPoses.side(i);
            arm.shell = e.arms.shell(tickDelta);
            arm.shellHeight = (float) ArmPoses.shellHeight(i);
            arm.floor = e.isOnGround() ? 0 : -1e6f;
            arm.seed = i % ArmPoses.SIDE * 1.9f + arm.side;
            CyborgArmRender.draw(ms, vcp, arm, t, near, light, overlay);
        }
    }

    /** From her space standing to her space as her torso leans (blocks). */
    private static Matrix4f torso(ModelPart body) {
        // her space is the model's turned upside down: y and z reversed
        return new Matrix4f().translation(body.pivotX * SIZE / 16, (24 - body.pivotY) * SIZE / 16, -body.pivotZ * SIZE / 16)
                .scale(1, -1, -1).mul(new Matrix4f(ClothMesh.rotation(body))).scale(1, -1, -1).translate(0, -24 * SIZE / 16, 0);
    }

    /** The dolphin under her left arm. */
    private static Matrix4f dolphin(ModelPart leftArm) {
        Vector3f c = KuroyoruCoat.dolphin(leftArm).mul(SIZE / 16), z = KuroyoruCoat.DOLPHIN;
        Vector3f x = new Vector3f(0.10f, 1, 0).cross(z).normalize(), y = new Vector3f(z).cross(x);
        return new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, c.x, c.y, c.z, 1);
    }

    // ---- The poses

    /**
     * The slim player model and her hair, posed by PlayerAnimations: a base pose (relaxed, her stance, then open: her arms out
     * of the way of the sixteen others), the run cycle, the keyframes of the current action. As long as she holds the dolphin,
     * her left arm doesn't do anything else.
     */
    public static class Model extends PlayerEntityModel<EntityKuroyoru> {

        private static final PlayerAnimations ANIM = new PlayerAnimations("kuroyoru");
        private static final int N = PlayerAnimations.N, BODY = PlayerAnimations.BODY, RARM = PlayerAnimations.RARM,
                LARM = PlayerAnimations.LARM;
        private static final float DEG = MathHelper.RADIANS_PER_DEGREE;

        /** The two locks in front of her shoulders, then her hair down her back (under the hood: hidden). */
        private static final Lock[] LOCKS = { front(-1), front(1), back(-3.2f), back(0), back(3.2f) };
        private static final int FRONT = 2;

        private static Lock front(int side) {
            return new Lock(3.85f * side, -5.2f, -4.35f, 0.6f, new Seg(2, 8, 1, 56, 16, 0.06f, 0.05f, -0.07f * side),
                    new Seg(2, 7, 1, 56, 25, 0.05f, 0.10f, 0.05f * side));
        }

        private static Lock back(float x) {
            return new Lock(x, -3.2f, 4.25f, 0.5f, 1.3f, 1, 1, new Seg(3, 6, 1, 56, 33, 0.05f, 0.05f, -0.03f * x),
                    new Seg(3, 6, 1, 56, 33, 0.02f, 0.02f, 0), new Seg(3, 6, 1, 56, 40, 0, 0.02f, 0));
        }

        private final HairLocks locks;
        private final float[] base = new float[N], pose = new float[N];

        public Model() {
            super(root(), true);
            locks = new HairLocks(head, LOCKS);
        }

        private static ModelPart root() {
            ModelData data = PlayerEntityModel.getTexturedModelData(Dilation.NONE, true);
            HairLocks.addTo(data.getRoot().getChild("head"), LOCKS);
            return TexturedModelData.of(data, 64, 64).createModel();
        }

        @Nullable
        private static String animName(byte a, EntityKuroyoru e) {
            return switch (a) {
                case EntityKuroyoru.ACT_SHOT -> e.isPhase2() ? "barrage" : "shot";
                case EntityKuroyoru.ACT_SWEEP -> "sweep";
                case EntityKuroyoru.ACT_BURST -> "burst";
                case EntityKuroyoru.ACT_LEAP -> e.isLeapFiring() && !e.isPhase2() ? "leap_fire" : "leap";
                case EntityKuroyoru.ACT_VOLLEY -> "volley";
                case EntityKuroyoru.ACT_TAUNT -> "taunt";
                case EntityKuroyoru.ACT_STEP -> "step";
                case EntityKuroyoru.ACT_PHASE -> "phase";
                case EntityKuroyoru.ACT_BARRAGE -> "barrage";
                case EntityKuroyoru.ACT_RAIN -> "rain";
                case EntityKuroyoru.ACT_WHIP -> "whip";
                case EntityKuroyoru.ACT_SPIN -> "spin";
                case EntityKuroyoru.ACT_SHELL -> "shell";
                case EntityKuroyoru.ACT_GREAT -> "great";
                case EntityKuroyoru.ACT_STUN -> "stun";
                case EntityKuroyoru.ACT_BEATEN -> "beaten";
                default -> null;
            };
        }

        private static float sm(float x) {
            x = MathHelper.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }

        /** 0 then up to 1 over [a, b], then down to 0 over [c, d]. */
        private static float env(float t, float a, float b, float c, float d) {
            return sm((t - a) / (b - a)) * (1 - sm((t - c) / (d - c)));
        }

        @Override
        public void setAngles(EntityKuroyoru e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            super.setAngles(e, limbAngle, limbDistance, age, headYaw, headPitch);
            float lookYaw = headYaw * DEG, lookPitch = headPitch * DEG;
            float t = e.clientActionTicks + (age - e.age), run = MathHelper.clamp(limbDistance * 3, 0, 1);
            byte a = e.clientAction;
            boolean out = e.isPhase2();
            ANIM.base(ANIM.basePose(out ? "open" : e.isFighting() ? "stance" : "relaxed"), e.isFighting(), age, run,
                    limbAngle * 0.6662f, base);
            if (!out) {   // the dolphin
                float[] hold = ANIM.basePose("relaxed");
                base[LARM] = hold[LARM] + 0.04f * MathHelper.sin(age * 0.11f) - 0.08f * run;
                base[LARM + 1] = hold[LARM + 1];
                base[LARM + 2] = hold[LARM + 2];
            }
            PlayerAnimations.Anim anim = ANIM.get(animName(a, e));
            if (anim != null) {
                PlayerAnimations.eval(anim, t, base, pose);
            } else {
                System.arraycopy(base, 0, pose, 0, N);
            }
            touches(e, a, t, lookPitch);
            head.xScale = head.yScale = head.zScale = HEAD;
            boolean looks = a != EntityKuroyoru.ACT_SHELL && a != EntityKuroyoru.ACT_BEATEN && a != EntityKuroyoru.ACT_STUN;
            PlayerAnimations.apply(this, pose, looks ? lookYaw : 0, looks ? lookPitch : 0);
            for (int i = FRONT; i < LOCKS.length; ++i) {
                locks.show(i, out);
            }
            locks.swing(limbAngle * 0.6662f, Math.min(1, limbDistance + 0.8f * e.coatSpeed), age);
        }

        /** What the keyframes can't say: her palm at the height of her target, the trembling of all that nitrogen. */
        private void touches(EntityKuroyoru e, byte a, float t, float lookPitch) {
            switch (a) {
                case EntityKuroyoru.ACT_SHOT -> {
                    if (!e.isPhase2()) {
                        pose[RARM] += lookPitch * sm((t - 3) / 4);
                    }
                }
                case EntityKuroyoru.ACT_VOLLEY -> pose[RARM] += lookPitch * sm((t - 8) / 5);
                case EntityKuroyoru.ACT_BURST -> pose[RARM] += lookPitch * sm((t - 4) / 2);
                case EntityKuroyoru.ACT_TAUNT -> pose[RARM] += lookPitch * env(t, 2, 5, 24, 28);
                case EntityKuroyoru.ACT_GREAT -> {
                    float p = t < EntityKuroyoru.GREAT_GO ? MathHelper.clamp(t / EntityKuroyoru.GREAT_LOCK, 0, 1) : 0;
                    pose[RARM] += MathHelper.sin(t * 3.1f) * 2.5f * DEG * p;
                    pose[LARM] += MathHelper.sin(t * 2.9f + 1) * 2.5f * DEG * p;
                    pose[BODY + 1] += MathHelper.sin(t * 2.7f) * 1.5f * DEG * p;
                }
                default -> {
                }
            }
        }

    }

    // ---- Her coat

    static class CoatFeature extends FeatureRenderer<EntityKuroyoru, Model> {

        /** How long it flies when she throws it away (ticks). */
        private static final float FLIGHT = 18;

        CoatFeature(FeatureRendererContext<EntityKuroyoru, Model> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, EntityKuroyoru e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            float gone = 0;
            if (e.isPhase2()) {
                gone = Math.max(0, (e.clientActionTicks + tickDelta - EntityKuroyoru.PHASE_OPEN) / FLIGHT);
                if (e.clientAction != EntityKuroyoru.ACT_PHASE || gone >= 1) {
                    return;
                }
            }
            if (e.isInvisible()) {
                return;
            }
            Model m = getContextModel();
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutout(SOLID));
            int overlay = LivingEntityRenderer.getOverlay(e, 0);
            float speed = MathHelper.lerp(tickDelta, e.prevCoatSpeed, e.coatSpeed), lift = MathHelper.lerp(tickDelta, e.prevCoatLift, e.coatLift);
            KuroyoruCoat coat = new KuroyoruCoat(m, animationProgress, Math.min(1, speed + gone), MathHelper.clamp(lift + gone * 0.6f, -0.4f, 1));
            ms.push();
            if (gone > 0) {   // thrown away: up, back, turning over, smaller and smaller
                float k = gone * (2 - gone), s = Math.max(0.02f, 1 - gone * gone);
                ms.translate(0, -1.6f * k, 2.6f * k);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-130 * k));
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(70 * k));
                ms.scale(s, s, s);
            }
            ms.push();
            m.head.rotate(ms);
            coat.drawHood(ms.peek(), vc, light, overlay);
            ms.pop();
            ms.push();
            m.body.rotate(ms);
            coat.drawCape(ms.peek(), vc, light, overlay);
            ms.pop();
            ms.pop();
        }

    }

}
