package cn.academy.cyborg.client;

import cn.academy.Resources;
import cn.academy.cyborg.CyborgEffects;
import cn.academy.cyborg.EntityWaterSlash;
import cn.academy.cyborg.WaterSlash;
import com.mojang.blaze3d.systems.RenderSystem;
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
 * Draws the cut that the blade of the Nitrogen Cutter leaves behind it (client only), like the trail of a sword: a crescent of cold
 * light streaked along the cut (the texture is made by tools/cyborg/water_slash.py), widest right behind the blade and pointed where
 * the cut started, a sharp white line where its end went; it thins toward that line and is gone in a few ticks. The frost that falls
 * from it is made of particles (EntityWaterSlash).
 * <p>
 * Until 2026-12-15 it was a sheet of water with a crest, foam and drops: the user wanted a blade rather than a fire hose.
 */
public class WaterSlashRender extends EntityRenderer<EntityWaterSlash> {

    private static final Identifier TRAIL = Resources.getTexture("effects/water_slash");
    private static final int BANDS = 4;
    /** How many times the texture repeats along the cut; how long a part of the crescent stays once the blade has passed (ticks). */
    private static final float REPEAT = 1.5f, FADE = 6;

    /** How much the view of the world is enlarged (its projection): the hands have their own, see CyborgHands. */
    static float zoom = 1;

    public WaterSlashRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public Identifier getTexture(EntityWaterSlash e) {
        return TRAIL;
    }

    @Override
    public void render(EntityWaterSlash e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        zoom = RenderSystem.getProjectionMatrix().m11();
        if (e.slash != null) {
            draw(ms, vcp, e.slash, e.reach, e.end, e.age + tickDelta, e.seed, dispatcher.camera.getPos().subtract(e.slash.from()));
        }
    }

    // ---- The crescent at a part of the cut

    /** Where the blade passed: since when, how far it went, how wide the crescent still is there, how bright. */
    private record Rib(float part, Vec3d dir, float since, float rim, float wide, float alpha) {}

    private static Rib rib(WaterSlash s, float[] reach, float part, float t) {
        float since = Math.max(0, t - WaterSlash.when(part) * CyborgEffects.WATER_TURN), old = MathHelper.clamp(since / FADE, 0, 1);
        float r = EntityWaterSlash.reach(reach, part), rim = r < WaterSlash.RANGE - 0.05 ? r - 0.04f : r;
        float tip = CyborgPartsRender.smooth(part / 0.22f);   // the crescent is pointed where the cut starts
        float wide = Math.min(1.5f, rim * 0.3f) * (float) Math.pow(1 - old, 0.8) * (0.2f + 0.8f * tip);
        return new Rib(part, s.toward(WaterSlash.angle(part)), since, rim, Math.max(0.01f, wide),
                (float) Math.pow(1 - old, 1.4) * (0.35f + 0.65f * tip));
    }

    /** A point of it: k from its inside (0) to the line its end followed (1), from the point the blade turns around. */
    private static Vec3d at(Rib r, float k) {
        return r.dir.multiply(r.rim - r.wide * (1 - k));
    }

    // ---- Drawing

    /** Everything, t ticks after the blade started to turn; cam: the camera, from the point it turns around. */
    static void draw(MatrixStack ms, VertexConsumerProvider vcp, WaterSlash s, float[] reach, float end, float t, int seed, Vec3d cam) {
        MatrixStack.Entry en = ms.peek();
        float edge = Math.min(end, WaterSlash.ease(t / CyborgEffects.WATER_TURN));
        int n = Math.max(1, MathHelper.ceil(edge * EntityWaterSlash.PARTS));
        Rib[] ribs = new Rib[n + 1];
        for (int i = 0; i <= n; ++i) {
            ribs[i] = rib(s, reach, Math.min(edge, i / (float) EntityWaterSlash.PARTS), t);
        }
        // the crescent
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(TRAIL));
        for (int i = 0; i < n; ++i) {
            for (int j = 0; j < BANDS; ++j) {
                float k0 = j / (float) BANDS, k1 = (j + 1) / (float) BANDS;
                sheet(en, vc, ribs[i], k0);
                sheet(en, vc, ribs[i], k1);
                sheet(en, vc, ribs[i + 1], k1);
                sheet(en, vc, ribs[i + 1], k0);
            }
        }
        // the line its end followed: its blue glow, then a wide white line; two streaks inside it, which break
        VertexConsumer lines = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(CyborgPartsRender.SOLID));
        for (int i = 0; i < n; ++i) {
            Rib a = ribs[i], b = ribs[i + 1];
            line(en, lines, a, b, 1, 0.14f, CyborgPartsRender.MIST_R, CyborgPartsRender.MIST_G, 0.34f, cam);
            line(en, lines, a, b, 1, 0.055f, CyborgPartsRender.WHITE_R, CyborgPartsRender.WHITE_G, 1f, cam);
            for (int l = 0; l < 2; ++l) {
                float gap = MathHelper.sin(i * (l == 0 ? 0.55f : 0.8f) + seed * (l + 1)) + 0.6f - Math.max(a.since, b.since) * 0.2f;
                if (gap > 0) {
                    line(en, lines, a, b, l == 0 ? 0.82f : 0.62f, 0.018f * Math.min(1, gap * 2), CyborgPartsRender.WHITE_R, CyborgPartsRender.WHITE_G, 0.8f, cam);
                }
            }
        }
    }

    /** The texture covers the whole width of the crescent, whatever it is: its inside stays clear. */
    private static void sheet(MatrixStack.Entry en, VertexConsumer vc, Rib r, float k) {
        vertex(en, vc, at(r, k), r.part * REPEAT, 0.004f + 0.992f * k, 1, 1, r.alpha);
    }

    private static void vertex(MatrixStack.Entry en, VertexConsumer vc, Vec3d p, float u, float v, float red, float green, float alpha) {
        vc.vertex(en, (float) p.x, (float) p.y, (float) p.z).color(red, green, 1, alpha).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    /** A line along the cut that faces the camera; it thins and fades with the crescent, a little later. */
    private static void line(MatrixStack.Entry en, VertexConsumer vc, Rib a, Rib b, float k, float half, float red, float green,
                             float alpha, Vec3d cam) {
        Vec3d p = at(a, k), q = at(b, k), side = q.subtract(p).crossProduct(cam.subtract(p));
        double l = side.length();
        if (l < 1e-6) {
            return;
        }
        side = side.multiply(1 / l);
        float ha = half * (0.4f + 0.6f * a.alpha), hb = half * (0.4f + 0.6f * b.alpha);
        float aa = alpha * (float) Math.sqrt(a.alpha), ab = alpha * (float) Math.sqrt(b.alpha);
        vertex(en, vc, p.add(side.multiply(ha)), 0.5f, 0.5f, red, green, aa);
        vertex(en, vc, p.subtract(side.multiply(ha)), 0.5f, 0.5f, red, green, aa);
        vertex(en, vc, q.subtract(side.multiply(hb)), 0.5f, 0.5f, red, green, ab);
        vertex(en, vc, q.add(side.multiply(hb)), 0.5f, 0.5f, red, green, ab);
    }

}
