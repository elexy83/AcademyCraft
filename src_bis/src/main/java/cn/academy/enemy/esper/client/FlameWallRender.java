package cn.academy.enemy.esper.client;

import cn.academy.enemy.esper.EntityFlameWall;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.model.ModelLoader;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Draws a wall of flames (client only) with the vanilla fire sprites (animated by the block atlas): a row of tall
 * sheets of fire along the wall, lower at its ends, and two lower rows in front and behind, half a column off, for
 * depth. They rise and die down with the wall (EntityFlameWall#rise); its particles come from the entity.
 */
public class FlameWallRender extends EntityRenderer<EntityFlameWall> {

    public FlameWallRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(EntityFlameWall e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        float rise = e.rise(tickDelta);
        if (rise > 0.01f) {
            Sprite s0 = ModelLoader.FIRE_0.getSprite(), s1 = ModelLoader.FIRE_1.getSprite();
            VertexConsumer vc = vcp.getBuffer(TexturedRenderLayers.getEntityCutout());
            float hw = e.getWallWidth() / 2, h = e.getWallHeight() * rise, t = e.age + tickDelta;
            int n = Math.max(1, MathHelper.ceil(hw * 2));
            float w = hw * 2 / n;
            ms.push();
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-e.getYaw()));   // x along the wall, z the way it faces
            MatrixStack.Entry en = ms.peek();
            for (int i = 0; i < n; ++i) {
                float x0 = -hw + i * w, x1 = x0 + w;
                float edge = Math.min(i + 0.5f, n - i - 0.5f), taper = 0.55f + 0.45f * Math.min(1, edge / 1.5f);
                float ch = h * taper * (0.9f + 0.1f * MathHelper.sin(t * 0.35f + i * 1.7f));
                boolean even = (i & 1) == 0;
                sheet(en, vc, x0, x1, ch * 1.08f, 0, even ? s0 : s1, (i & 2) != 0);
                float off = w * 0.3f;
                sheet(en, vc, x0 + off, x1 + off, ch * 0.8f, 0.28f, even ? s1 : s0, !even);
                sheet(en, vc, x0 - off, x1 - off, ch * 0.8f, -0.28f, even ? s1 : s0, even);
            }
            ms.pop();
        }
        super.render(e, yaw, tickDelta, ms, vcp, light);
    }

    /** A sheet of fire from the ground to height y1, from x0 to x1 at depth z, both faces (mirror: flipped sprite). */
    private static void sheet(MatrixStack.Entry en, VertexConsumer vc, float x0, float x1, float y1, float z, Sprite s,
                              boolean mirror) {
        float u0 = s.getMinU(), u1 = s.getMaxU(), v0 = s.getMinV(), v1 = s.getMaxV();
        if (mirror) {
            float k = u0;
            u0 = u1;
            u1 = k;
        }
        vertex(en, vc, x0, 0, z, u0, v1);
        vertex(en, vc, x1, 0, z, u1, v1);
        vertex(en, vc, x1, y1, z, u1, v0);
        vertex(en, vc, x0, y1, z, u0, v0);
        vertex(en, vc, x0, y1, z, u0, v0);
        vertex(en, vc, x1, y1, z, u1, v0);
        vertex(en, vc, x1, 0, z, u1, v1);
        vertex(en, vc, x0, 0, z, u0, v1);
    }

    private static void vertex(MatrixStack.Entry en, VertexConsumer vc, float x, float y, float z, float u, float v) {
        vc.vertex(en, x, y, z).color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, 0, 1, 0);
    }

    @Override
    public Identifier getTexture(EntityFlameWall e) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }

}
