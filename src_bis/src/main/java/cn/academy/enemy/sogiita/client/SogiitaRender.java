package cn.academy.enemy.sogiita.client;

import cn.academy.Resources;
import cn.academy.enemy.client.PlayerAnimations;
import cn.academy.enemy.sogiita.EntitySogiita;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.Frustum;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Sogiita Gunha: the player model with his skin (a plain red T-shirt, white trousers, black shoes), animated by keyframes
 * (PlayerAnimations, assets/academy/animations/sogiita.json); his hair in volume (SogiitaHair), his white jacket just laid on
 * his shoulders and his headband (SogiitaDress), that are real cloth and follow what he does (SogiitaBody, SogiitaCloth); his
 * eyes red when he charges. What his blows make is in SogiitaFx. Spec: SOGIITA_GUNHA.md, « Refonte ».
 */
public class SogiitaRender extends MobEntityRenderer<EntitySogiita, SogiitaRender.Model> {

    static final Identifier TEXTURE = Resources.getTexture("entities/sogiita_gunha");
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");

    public SogiitaRender(EntityRendererFactory.Context ctx) {
        super(ctx, new Model(ctx.getPart(EntityModelLayers.PLAYER)), 0.5f);
        addFeature(new DressFeature(this));
    }

    @Override
    public Identifier getTexture(EntitySogiita e) {
        return TEXTURE;
    }

    @Override
    public void render(EntitySogiita e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        if (!e.isVanished()) {   // a blink: gone in his smoke
            super.render(e, yaw, tickDelta, ms, vcp, light);
        }
    }

    @Override
    public boolean shouldRender(EntitySogiita e, Frustum frustum, double x, double y, double z) {
        // the light in his fist, the beam that comes out of it: his pose says where it is, even when he is out of the picture
        return e.clientAction == EntitySogiita.ACT_CHARGE || e.clientAction == EntitySogiita.ACT_SUPER || super.shouldRender(e, frustum, x, y, z);
    }

    // ---- The poses

    /**
     * The player model posed by PlayerAnimations: a base pose (his fighting stance with a bounce, arms crossed when
     * he follows, relaxed; the run cycle as he moves), the keyframes of the current action over it, a few touches
     * (trembling while he charges, the pointing arm aimed, the wave, the laugh). The torso bends at the hips and turns;
     * the shoulders follow; the hips drop as the legs spread (the feet stay on the ground).
     */
    public static class Model extends PlayerEntityModel<EntitySogiita> {

        private static final PlayerAnimations ANIM = new PlayerAnimations("sogiita");
        private static final int N = PlayerAnimations.N, HEAD = PlayerAnimations.HEAD, BODY = PlayerAnimations.BODY,
                RARM = PlayerAnimations.RARM;
        private static final float DEG = MathHelper.RADIANS_PER_DEGREE;

        private final float[] base = new float[N], pose = new float[N];

        public Model(ModelPart root) {
            super(root, false);
            hat.visible = false;   // his hair is in volume
        }

        static float sm(float x) {
            x = MathHelper.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }

        /** 0 then up to 1 over [a, b], then down to 0 over [c, d]. */
        static float env(float t, float a, float b, float c, float d) {
            return sm((t - a) / (b - a)) * (1 - sm((t - c) / (d - c)));
        }

        @Nullable
        static String animName(byte a, byte arg) {
            return switch (a) {
                case EntitySogiita.ACT_PUNCH -> arg == 1 ? "punch_l" : "punch_r";
                case EntitySogiita.ACT_SWEEP -> "sweep";
                case EntitySogiita.ACT_CHOP -> "chop";
                case EntitySogiita.ACT_UPPERCUT -> "uppercut";
                case EntitySogiita.ACT_AIR_COMBO -> "air_hook";
                case EntitySogiita.ACT_SLAM -> "slam";
                case EntitySogiita.ACT_CHARGE -> "charge";
                case EntitySogiita.ACT_SUPER -> "super";
                case EntitySogiita.ACT_RUSH -> "dash_strike";
                case EntitySogiita.ACT_RING -> "ring";
                case EntitySogiita.ACT_DIVE -> "dive";
                case EntitySogiita.ACT_POINT -> "point";
                case EntitySogiita.ACT_DASH -> "dash";
                case EntitySogiita.ACT_PHASE -> "phase";
                case EntitySogiita.ACT_KNEEL -> "kneel";
                case EntitySogiita.ACT_LEAVE -> "leave";
                case EntitySogiita.ACT_LAND -> "land";
                default -> null;
            };
        }

        /** The ticks of the keyframes, t ticks into the action: a charge and his rest after a dive are as long as their detail says. */
        static float keyTicks(byte a, byte arg, float t) {
            return switch (a) {
                case EntitySogiita.ACT_CHARGE -> t * 30 / Math.max(1, arg);
                case EntitySogiita.ACT_LAND -> t * 22 / Math.max(1, arg);
                default -> t;
            };
        }

        @Override
        public void setAngles(EntitySogiita e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            super.setAngles(e, limbAngle, limbDistance, age, headYaw, headPitch);
            float lookYaw = head.yaw, lookPitch = head.pitch;
            float t = e.clientActionTicks + (age - e.age);
            byte a = e.clientAction;
            byte mode = e.getMode();
            boolean fight = e.isFighting() || mode == EntitySogiita.MODE_DUEL || mode == EntitySogiita.MODE_GREET;
            float[] kind = ANIM.basePose(fight ? "stance" : mode == EntitySogiita.MODE_FOLLOW ? "crossed" : "relaxed");
            ANIM.base(kind, fight, age, MathHelper.clamp(limbDistance * 3, 0, 1), limbAngle * 0.6662f, base);
            float keys = keyTicks(a, e.getArg(), t), delta = age - e.age;
            SogiitaBody body = SogiitaBody.of(e);
            body.pose(e.clientActionId, ANIM.get(animName(a, e.getArg())), keys, kind, base, age, pose);
            touches(a, t, Math.max(1, e.getArg()), lookPitch);
            PlayerAnimations.apply(this, pose, lookYaw, lookPitch);
            body.follow(this, MathHelper.lerp(delta, e.prevX, e.getX()), MathHelper.lerp(delta, e.prevY, e.getY()), MathHelper.lerp(delta, e.prevZ, e.getZ()),
                    MathHelper.lerpAngleDegrees(delta, e.prevBodyYaw, e.bodyYaw), a, keys / 20);
        }

        /** What the keyframes can't say: trembling with power, the arm aimed at him, the wave, the laugh. */
        private void touches(byte a, float t, float chargeLen, float lookPitch) {
            switch (a) {
                case EntitySogiita.ACT_CHARGE -> {
                    float p = MathHelper.clamp(t / chargeLen, 0, 1);
                    pose[RARM] += MathHelper.sin(t * 3.1f) * 2.2f * DEG * p;
                    pose[BODY + 1] += MathHelper.sin(t * 2.7f) * 1.5f * DEG * p;
                }
                case EntitySogiita.ACT_POINT -> pose[RARM] += lookPitch * env(t, 2, 4, 26, 30);
                case EntitySogiita.ACT_PHASE -> pose[RARM + 2] += MathHelper.sin(t * 2.3f) * 2 * DEG * env(t, 12, 14, 62, 66);
                case EntitySogiita.ACT_KNEEL -> pose[HEAD] += MathHelper.sin(t * 1.6f) * 4 * DEG * env(t, 24, 27, 53, 56);
                case EntitySogiita.ACT_LEAVE -> pose[RARM + 2] += MathHelper.sin(t * 0.7f) * 18 * DEG * env(t, 2, 4, 21, 23);
                default -> {
                }
            }
        }

    }

    // ---- What he wears

    /** His hair, his jacket, his headband; his eyes, red when he charges, strikes his Super Sugoi Punch and raises his wall. */
    static class DressFeature extends FeatureRenderer<EntitySogiita, Model> {

        DressFeature(FeatureRendererContext<EntitySogiita, Model> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, EntitySogiita e, float limbAngle,
                           float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            SogiitaBody b = SogiitaBody.of(e);
            SogiitaCloth c = b.cloth;
            int overlay = LivingEntityRenderer.getOverlay(e, 0);
            double far = MinecraftClient.getInstance().getEntityRenderDispatcher().getSquaredDistanceToCamera(e);
            SogiitaDress.draw(new SogiitaDress.Pen(vcp.getBuffer(SogiitaDress.COAT_LAYER), ms.peek(), light, overlay), c, b.parts,
                    far < 144 ? 3 : far < 1600 ? 2 : 1, far < 256 ? 0 : 1);
            SogiitaCloth.Part head = c.parts[SogiitaCloth.HEAD];
            SogiitaHair.draw(new SogiitaDress.Pen(vcp.getBuffer(RenderLayer.getEntityCutout(SogiitaDress.HAIR)), ms.peek(), light, overlay), head, b.hair,
                    thrownBack(head, c.parts[SogiitaCloth.BODY]), SogiitaBody.clock.getAsDouble());
            if (redEyes(e.clientAction, Model.keyTicks(e.clientAction, e.getArg(), e.clientActionTicks + tickDelta))) {
                // the pixels of his skin's eyes
                SogiitaDress.Pen pen = new SogiitaDress.Pen(vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID)), ms.peek(),
                        LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
                pen.color(255, 40, 40);
                pen.normal(0, 1, 0);
                for (int x = -3; x <= 1; x += 4) {
                    for (int i = 0; i < 4; ++i) {
                        double px = x + (i == 1 || i == 2 ? 2 : 0), py = i < 2 ? 3 : 4, pz = 4.08;
                        pen.put(head.x(px, py, pz), head.y(px, py, pz), head.z(px, py, pz), .5f, .5f);
                    }
                }
            }
        }

        private static boolean redEyes(byte act, float t) {
            return act == EntitySogiita.ACT_CHARGE ? t > 5 : act == EntitySogiita.ACT_SUPER || act == EntitySogiita.ACT_PHASE;
        }

        /** How far his head is thrown back from his torso (radians): the angle of the one's up in the other's frame. */
        private static double thrownBack(SogiitaCloth.Part head, SogiitaCloth.Part torso) {
            double[] h = head.m, t = torso.m;
            return Math.atan2(-(t[2] * h[1] + t[5] * h[4] + t[8] * h[7]), t[1] * h[1] + t[4] * h[4] + t[7] * h[7]);
        }

    }

}
