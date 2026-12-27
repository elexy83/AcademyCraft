package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgData.Act;
import cn.academy.cyborg.CyborgEffects;
import cn.academy.cyborg.CyborgPart;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The cyborg parts of the player in first person (client only, see CYBORG.md): what is on his arms when the game draws them; the
 * arm whose part works, raised by this class instead of the hand of the game (the railgun arm, the nitrogen cutter, the blade);
 * the extra arm, which comes over his right shoulder when it fires; the remote control projected by a Quick Iris. Space of
 * draw(): the one of the hands of the game (+x right, +y up, -z forward, the eye at the origin).
 */
public final class CyborgHands {

    private CyborgHands() {}

    private static final float HALF = (float) Math.PI / 2;

    /** The game is drawing an arm in first person: the poses seen from outside (CyborgPoses) don't apply. */
    private static boolean drawing;

    static boolean drawing() {
        return drawing;
    }

    /** Around PlayerEntityRenderer#renderArm (PlayerEntityRendererMixin). */
    public static void beforeArm() {
        drawing = true;
    }

    public static void afterArm(MatrixStack ms, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                                PlayerEntityModel<?> model, ModelPart arm) {
        drawing = false;
        CyborgData d = CyborgData.find(p);
        if (d != null && d.any()) {
            CyborgPartsRender.onArm(ms, vcp, light, model, p, d, tick(), arm == model.leftArm, CyborgPartsRender.slim(p), false, false);
        }
    }

    private static float tick() {
        return MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
    }

    // ---- The arm whose part works

    private static float raised(CyborgData d, Arm arm, float tick) {
        if (arm == Arm.RIGHT) {
            return d.has(CyborgPart.RAILGUN_ARM) ? CyborgPartsRender.aiming(d, tick) : 0;
        }
        return d.has(CyborgPart.WATER_CUTTER) ? CyborgPartsRender.watering(d, tick) :
                d.has(CyborgPart.ULTRASONIC_BLADE) ? CyborgPartsRender.slashing(d, tick) : 0;
    }

    /** Whether the game must not draw that hand, nor what it holds. */
    public static boolean busy(AbstractClientPlayerEntity p, Arm arm, float tick) {
        CyborgData d = CyborgData.find(p);
        return d != null && d.any() && raised(d, arm, tick) > 0.01f;
    }

    /** From the space of the hands to the one of the player model, the pivot of the arm where the raised arm is. */
    private static void raise(MatrixStack ms, ModelPart arm, CyborgData d, boolean left, float k, float tick, float t) {
        float s = left ? 1 : -1;   // in the space of the player model, his left is +x
        ms.scale(-1, -1, 1);
        if (left && d.has(CyborgPart.ULTRASONIC_BLADE)) {
            float cut = CyborgPartsRender.cut(d, tick);
            // the flat of the blade up: it sweeps from his left to his right
            ms.translate(0.36f - 0.22f * cut, MathHelper.lerp(k, 1.2f, 0.46f), 0.02f);
            ms.multiply(RotationAxis.POSITIVE_Z.rotation(-HALF));
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(-0.12f));
            ms.multiply(RotationAxis.POSITIVE_X.rotation(-MathHelper.lerp(cut, 0.90f, 2.45f)));
        } else if (left) {   // straight, it cuts from high on his left to low on his right, his shoulder goes with it; his palm down
            float a = CyborgPartsRender.waterAngle(d, tick);
            ms.translate(0.24f + 0.05f * a, MathHelper.lerp(k, 1.2f, 0.42f) - 0.03f * a, -0.10f);
            ms.multiply(RotationAxis.POSITIVE_Z.rotation(-0.30f));   // (a sweep tilted by 17 degrees)
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(-a));
            ms.multiply(RotationAxis.POSITIVE_X.rotation(-HALF - 0.04f));
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(HALF * k));   // the slit on the back of his hand up, flat
        } else {
            float kick = CyborgPartsRender.kick(d, tick), shake = CyborgPartsRender.charge(d, tick);
            ms.translate(s * 0.40f, MathHelper.lerp(k, 1.2f, 0.36f) + 0.004f * shake * MathHelper.sin(t * 3.1f),
                    -0.22f + 0.14f * kick + 0.003f * shake * MathHelper.sin(t * 4.3f));
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(s * 0.05f));
            ms.multiply(RotationAxis.POSITIVE_X.rotation(-HALF - 0.10f - 0.10f * kick));
        }
        ms.translate(-arm.pivotX / 16f, -arm.pivotY / 16f, -arm.pivotZ / 16f);
    }

    /** After the hands of the game (HeldItemRendererMixin). */
    public static void draw(MatrixStack ms, VertexConsumerProvider vcp, ClientPlayerEntity p, int light, float tick) {
        CyborgData d = CyborgData.find(p);
        if (d == null || !d.any() || p.isInvisible()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerEntityRenderer renderer)) {
            return;
        }
        float t = p.age + tick;
        for (Arm arm : Arm.values()) {
            float k = raised(d, arm, tick);
            if (k <= 0.01f) {
                continue;
            }
            boolean left = arm == Arm.LEFT;
            ModelPart part = left ? renderer.getModel().leftArm : renderer.getModel().rightArm;
            ms.push();
            raise(ms, part, d, left, k, tick, t);
            if (left) {
                renderer.renderLeftArm(ms, vcp, light, p);
            } else {
                renderer.renderRightArm(ms, vcp, light, p);
            }
            ms.pop();
            if (left && d.has(CyborgPart.WATER_CUTTER)) {
                float flow = CyborgPartsRender.flow(d, tick);
                Vec3d tip = flow > 0 ? CyborgPartsRender.waterTip(d, tick) : null;
                if (tip != null) {
                    MatrixStack q = new MatrixStack();   // where its nozzle is
                    raise(q, part, d, true, k, tick, t);
                    part.rotate(q);
                    q.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
                    Vector3f from = q.peek().getPositionMatrix().transformPosition(CyborgPartsRender.nozzle(CyborgPartsRender.slim(p)));
                    // to the edge of its cut: the world isn't seen with the same field of view as the hands
                    Camera c = mc.getEntityRenderDispatcher().camera;
                    Quaternionf back = c.getRotation().conjugate(new Quaternionf());
                    Vector3f to = tip.subtract(c.getPos()).toVector3f().rotate(back);
                    Vector3f move = CyborgPartsRender.waterMove(d, tick).toVector3f().rotate(back);
                    float zoom = WaterSlashRender.zoom / RenderSystem.getProjectionMatrix().m11();
                    CyborgPartsRender.waterBlade(ms, vcp, from, to.mul(zoom, zoom, 1), move.mul(zoom, zoom, 1), new Vector3f(), flow, t);
                }
            }
            if (left && d.has(CyborgPart.ULTRASONIC_BLADE)) {
                float s = d.since(Act.SLASH, tick);
                if (s > CyborgEffects.SLASH - 1 && s < CyborgEffects.SLASH + 7) {
                    ms.push();
                    ms.scale(-1, 1, -1);
                    ms.translate(0, -0.26f, 0);
                    CyborgPartsRender.trail(ms, vcp, CyborgPartsRender.cut(d, tick), 48, -56, 1.0f, 2.4f,
                            0.75f * (1 - CyborgPartsRender.smooth((s - CyborgEffects.SLASH - 2) / 5)));
                    ms.pop();
                }
            }
        }
        if (d.has(CyborgPart.CYBORG_ARM)) {
            extraArm(ms, vcp, p, d, light, tick, t);
        }
        if (d.usable(CyborgPart.QUICK_IRIS)) {
            ms.push();
            ms.translate(0.30f, -0.16f, -0.62f);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-18));
            ms.scale(0.62f, 0.62f, 0.62f);
            CyborgPartsRender.hologram(ms, vcp, p);
            ms.pop();
        }
    }

    /** It comes over his right shoulder, its palm turned to the one it aims at. */
    private static void extraArm(MatrixStack ms, VertexConsumerProvider vcp, ClientPlayerEntity p, CyborgData d, int light,
                                 float tick, float t) {
        float s = d.since(Act.LANCE, tick);
        if (s < 0 || s > 26 || d.shorted > 0) {
            return;
        }
        float aim = s < 15 ? CyborgPartsRender.smooth(s / 5) : 1 - CyborgPartsRender.smooth((s - 15) / 11);
        float back = s < CyborgEffects.AIM || s > 18 ? 0 : s < CyborgEffects.AIM + 1.5f ? (s - CyborgEffects.AIM) / 1.5f :
                1 - CyborgPartsRender.smooth((s - CyborgEffects.AIM - 1.5f) / 8);
        Vec3d dir = new Vec3d(0, 0, -1);
        Entity e = p.getWorld().getEntityById(d.arg(Act.LANCE));
        if (e != null) {   // toward him, in the space of the hands
            Vec3d f = p.getRotationVec(tick), to = e.getLerpedPos(tick).add(0, e.getHeight() * 0.55, 0)
                    .subtract(p.getCameraPosVec(tick)).normalize();
            double a = Math.toRadians(p.getYaw(tick));
            Vec3d r = new Vec3d(-Math.cos(a), 0, -Math.sin(a)), u = r.crossProduct(f);
            dir = new Vec3d(to.dotProduct(r), to.dotProduct(u), -Math.max(0.3, to.dotProduct(f))).normalize();
        }
        CyborgArmRender.Arm a = new CyborgArmRender.Arm();
        a.nozzle = true;
        a.seed = p.getId() * 1.7f;
        a.length = 1.55f;
        set(a.root, 0.78f, -0.10f, 0.50f);
        set(a.out, 0.25f, 1, -0.10f);
        float k = 0.16f * back;
        set(a.wrist, MathHelper.lerp(aim, 0.95f, 0.44f) - (float) dir.x * k, MathHelper.lerp(aim, 0.55f, 0.16f) - (float) dir.y * k,
                MathHelper.lerp(aim, 0.45f, -0.64f) - (float) dir.z * k);
        set(a.palm, (float) dir.x, (float) dir.y, (float) dir.z);
        set(a.fingers, -0.25f, 1, 0);
        set(a.arrival, -0.30f, 0.35f, -0.9f);
        CyborgArmRender.draw(ms, vcp, a, t, true, light, OverlayTexture.DEFAULT_UV);
    }

    private static void set(float[] v, float x, float y, float z) {
        v[0] = x;
        v[1] = y;
        v[2] = z;
    }

}
