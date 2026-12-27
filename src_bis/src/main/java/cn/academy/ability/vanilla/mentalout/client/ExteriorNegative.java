package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.lambdalib2.util.GameTimer;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Exterior's wave (client only; 3A of POWER_DESIGN.md § 11, tools/mentalout/animatic.py, ext_negative): from the
 * caster's feet a front grows to the edge of the zone, fast then slowing down (MOEffects.exteriorGrowTicks: 0.6 s at
 * 20 blocks, 1.7 s at 200), and behind it everything seen turns into a low-contrast negative, held 0.8 s once at the
 * edge, then gone in 0.5 s. Each mob stops as the front reaches it (MindControl.exterior). The sky is left as it is;
 * the hand of a player inside the front turns too.
 * <p>
 * Two passes of the core shader academy:mo_negative over the screen: the world, at the end of its rendering (its
 * depth gives each pixel's distance to the caster's feet), and the hand after it (cleared depth: only the hand's
 * pixels, at the camera's distance). Each draws into a copy, then copied back. The stars in the eyes are drawn after
 * the world's pass (MindStarFeature.flush): they keep their tones, as in the approved clips.
 */
public final class ExteriorNegative {

    private ExteriorNegative() {}

    private static final double HOLD = 0.8, FADE = 0.5;

    private static ShaderProgram program;
    private static GlUniform invViewProj, centerRel, front, strength, handBand;
    private static SimpleFramebuffer copy;

    private record Wave(Vec3d center, double radius, double start) {}

    /** The last wave (a new one replaces it). */
    private static Wave wave;

    static void register() {
        CoreShaderRegistrationCallback.EVENT.register(ctx ->
                ctx.register(AcademyCraft.id("mo_negative"), VertexFormats.POSITION, p -> {
                    program = p;
                    invViewProj = p.getUniform("InvViewProj");
                    centerRel = p.getUniform("CenterRel");
                    front = p.getUniform("Front");
                    strength = p.getUniform("Strength");
                    handBand = p.getUniform("HandBand");
                }));
        WorldRenderEvents.START.register(ctx -> MindStarFeature.worldStarts());
        WorldRenderEvents.END.register(ExteriorNegative::world);
    }

    static void start(Vec3d center, double radius) {
        wave = new Wave(center, radius, GameTimer.getTime());
    }

    static void clear() {
        wave = null;
    }

    /** The wave now: { its front (blocks), the negative's strength }, or null once over. */
    private static double[] now() {
        Wave w = wave;
        if (w == null) {
            return null;
        }
        double u = GameTimer.getTime() - w.start;
        double[] st = at(w.radius, u);
        if (st == null && u >= 0) {
            wave = null;
        }
        return st;
    }

    /** A wave of that radius u seconds after it left: { its front (blocks), the negative's strength }, or null. */
    public static double[] at(double radius, double u) {
        double grow = MOEffects.exteriorGrowTicks(radius) / 20.0;
        if (u < 0 || u > grow + HOLD + FADE) {
            return null;
        }
        double k = 1 - Math.min(1, u / grow);
        return new double[] { radius * (1 - k * k), 1 - MindStars.smooth((u - grow - HOLD) / FADE) };
    }

    /** The negative of a colour c (0 to 1, as seen) by band (0 to 1): mo_negative.fsh. */
    public static double negative(double c, double band) {
        double n = (1 - c) * 0.30 + 0.36;
        return Math.pow(Math.pow(c, 2.2) + (Math.pow(n, 2.2) - Math.pow(c, 2.2)) * band, 1 / 2.2);
    }

    /** The world's end: its negative, then its stars. */
    private static void world(WorldRenderContext ctx) {
        double[] st = now();
        if (st != null && program != null) {
            Vec3d c = wave.center.subtract(ctx.camera().getPos());
            Matrix4f inv = new Matrix4f(ctx.projectionMatrix()).mul(ctx.positionMatrix()).invert();
            pass(inv, c, st[0], st[1], -1);
        }
        MindStarFeature.flush(ctx);
    }

    /** After GameRenderer#renderHand (GameRendererMixin). */
    public static void hand() {
        double[] st = now();
        if (st == null || program == null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        double d = mc.gameRenderer.getCamera().getPos().distanceTo(wave.center);
        double band = Math.max(0, Math.min(1, (st[0] - d) / 0.8)) * st[1];
        if (band > 0.002) {
            pass(new Matrix4f(), Vec3d.ZERO, 0, 0, band);
        }
    }

    private static void pass(Matrix4f inv, Vec3d c, double frontRadius, double strengthNow, double hand) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Framebuffer main = mc.getFramebuffer();
        int w = main.textureWidth, h = main.textureHeight;
        if (copy == null) {
            copy = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
        } else if (copy.textureWidth != w || copy.textureHeight != h) {
            copy.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
        }
        int tex0 = RenderSystem.getShaderTexture(0), tex1 = RenderSystem.getShaderTexture(1);

        copy.beginWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, main.getColorAttachment());
        RenderSystem.setShaderTexture(1, main.getDepthAttachment());
        if (invViewProj != null) invViewProj.set(inv);
        if (centerRel != null) centerRel.set((float) c.x, (float) c.y, (float) c.z);
        if (front != null) front.set((float) frontRadius);
        if (strength != null) strength.set((float) strengthNow);
        if (handBand != null) handBand.set((float) hand);
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
        bb.vertex(-1, -1, 0);
        bb.vertex(1, -1, 0);
        bb.vertex(1, 1, 0);
        bb.vertex(-1, 1, 0);
        BufferRenderer.drawWithGlobalProgram(bb.end());

        // the copy back over the screen (its colour only: the depth stays the world's)
        GlStateManager._glBindFramebuffer(0x8CA8, copy.fbo); // GL_READ_FRAMEBUFFER
        GlStateManager._glBindFramebuffer(0x8CA9, main.fbo); // GL_DRAW_FRAMEBUFFER
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, 0x4000, 0x2600); // GL_COLOR_BUFFER_BIT, GL_NEAREST
        main.beginWrite(true);

        RenderSystem.setShaderTexture(0, tex0);
        RenderSystem.setShaderTexture(1, tex1);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

}
