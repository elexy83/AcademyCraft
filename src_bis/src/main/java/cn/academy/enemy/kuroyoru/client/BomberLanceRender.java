package cn.academy.enemy.kuroyoru.client;

import cn.academy.enemy.kuroyoru.EntityBomberLance;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Draws the lances of Bomber Lance (client only): a spindle of compressed nitrogen, white, that thins to its point, swirls
 * around it. The same function as lance() in tools/kuroyoru/kuroyoru_look.py, which previews it.
 */
public class BomberLanceRender extends EntityRenderer<EntityBomberLance> {

    /** Its profile: how far along it, how thick there. */
    private static final float[][] PROFILE = { { 0, 0.35f }, { 0.05f, 0.8f }, { 0.14f, 1 }, { 0.35f, 0.86f }, { 0.6f, 0.6f },
            { 0.82f, 0.32f }, { 1, 0 } };

    public BomberLanceRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(EntityBomberLance e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        Vec3d v = e.getVelocity();
        if (v.lengthSquared() > 1e-6) {
            float t = e.age + tickDelta, size = e.getSize(), length = size * EntityBomberLance.LENGTH * Math.min(1, 0.35f + t * 0.35f);
            Vec3d d = v.normalize();
            lance(ms, vcp, new Vec3d(0, e.getHeight() / 2, 0).subtract(d.multiply(length * EntityBomberLance.MIDDLE)), d, length,
                    size, t, 1, dispatcher.getSquaredDistanceToCamera(e) < 40 * 40);
        }
        super.render(e, yaw, tickDelta, ms, vcp, light);
    }

    @Override
    public boolean shouldRender(EntityBomberLance e, Frustum frustum, double x, double y, double z) {
        return e.shouldRender(x, y, z) && frustum.isVisible(e.getVisibilityBoundingBox().expand(e.getSize() * EntityBomberLance.LENGTH));
    }

    @Override
    public Identifier getTexture(EntityBomberLance e) {
        return KuroyoruRender.SOLID;
    }

    /**
     * A lance in the current space: its tail at o, along d (a unit vector), r: its radius; t: ticks (it swirls), strength: how
     * opaque; near: its swirls too.
     */
    static void lance(MatrixStack ms, VertexConsumerProvider vcp, Vec3d o, Vec3d d, float length, float r, float t,
                      float strength, boolean near) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(KuroyoruRender.SOLID));
        MatrixStack.Entry en = ms.peek();
        Vec3d u = (Math.abs(d.y) < 0.9 ? d.crossProduct(new Vec3d(0, 1, 0)) : d.crossProduct(new Vec3d(1, 0, 0))).normalize();
        Vec3d w = d.crossProduct(u);
        int n = near ? 12 : 6;
        for (int layer = 0; layer < 2; ++layer) {
            float k = layer == 0 ? 0.55f : 1, a = (layer == 0 ? 0.75f : 0.30f) * strength;
            float red = layer == 0 ? 0.97f : 0.82f, green = layer == 0 ? 0.99f : 0.93f;
            for (int i = 0; i + 1 < PROFILE.length; ++i) {
                float s0 = PROFILE[i][0] * length, q0 = PROFILE[i][1] * r * k, s1 = PROFILE[i + 1][0] * length,
                        q1 = PROFILE[i + 1][1] * r * k;
                for (int j = 0; j < n; ++j) {
                    float a0 = (float) (2 * Math.PI) * j / n, a1 = (float) (2 * Math.PI) * (j + 1) / n;
                    corner(en, vc, o, d, u, w, s0, q0, a0, red, green, a);
                    corner(en, vc, o, d, u, w, s0, q0, a1, red, green, a);
                    corner(en, vc, o, d, u, w, s1, q1, a1, red, green, a);
                    corner(en, vc, o, d, u, w, s1, q1, a0, red, green, a);
                }
            }
        }
        if (!near) {
            return;
        }
        int steps = 20;
        for (int k = 0; k < 3; ++k) {   // the swirls
            for (int j = 0; j < steps; ++j) {
                float f0 = j / (float) steps, f1 = (j + 1) / (float) steps;
                float a0 = (float) (2 * Math.PI) * (k / 3f + f0 * 1.9f) - t * 0.5f, a1 = (float) (2 * Math.PI) * (k / 3f + f1 * 1.9f) - t * 0.5f;
                float q0 = (thick(f0) * 1.16f + 0.05f) * r, q1 = (thick(f1) * 1.16f + 0.05f) * r;
                float a = 0.8f * strength * MathHelper.sin((float) Math.PI * (j + 0.5f) / steps);
                corner(en, vc, o, d, u, w, f0 * 0.96f * length, q0, a0, 1, 1, a);
                corner(en, vc, o, d, u, w, f1 * 0.96f * length, q1, a1, 1, 1, a);
                corner(en, vc, o, d, u, w, (f1 * 0.96f + 0.0192f) * length, q1, a1 + 0.32f, 1, 1, a);
                corner(en, vc, o, d, u, w, (f0 * 0.96f + 0.0192f) * length, q0, a0 + 0.32f, 1, 1, a);
            }
        }
    }

    private static float thick(float f) {
        for (int i = 0; i + 1 < PROFILE.length; ++i) {
            if (f <= PROFILE[i + 1][0]) {
                return MathHelper.map(f, PROFILE[i][0], PROFILE[i + 1][0], PROFILE[i][1], PROFILE[i + 1][1]);
            }
        }
        return 0;
    }

    /** A point of it: s along it, q from its axis, at an angle. Its normal is straight up: the same light everywhere. */
    private static void corner(MatrixStack.Entry en, VertexConsumer vc, Vec3d o, Vec3d d, Vec3d u, Vec3d w, float s, float q,
                               float an, float red, float green, float alpha) {
        float c = MathHelper.cos(an) * q, e = MathHelper.sin(an) * q;
        vc.vertex(en, (float) (o.x + d.x * s + u.x * c + w.x * e), (float) (o.y + d.y * s + u.y * c + w.y * e),
                        (float) (o.z + d.z * s + u.z * c + w.z * e)).color(red, green, 1, alpha).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

}
