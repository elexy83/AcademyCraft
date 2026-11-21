package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL20;
import cn.lambdalib2.render.legacy.LegacyShaderProgram;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ResourceUtils;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.LinkedList;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * class WaveEffectUI of WaveEffectUI.scala (client only): the ripples drawn on the screen while VecDeviation /
 * VecReflection is active.
 * <p>
 * The original drew them with LambdaLib2's RenderPass (vm_wave.glsl, one instance per ripple). Here the same shader
 * (vm_wave_port.vert / .frag) is a legacy program drawn once per ripple, with the material's settings (depth test
 * always, no depth writes, SrcAlpha / OneMinusSrcAlpha blending) and its own copy of glow_circle with the original
 * import settings (bilinear filtering, clamped).
 */
public class WaveEffectUI {

    public final float maxAlpha;
    public final float avgSize;
    public final float intensity;

    private static class Ripple {
        final float life;
        final float posX, posY;
        double timeAlive;
        float size;

        Ripple(float life, float posX, float posY, double timeAlive, float size) {
            this.life = life;
            this.posX = posX;
            this.posY = posY;
            this.timeAlive = timeAlive;
            this.size = size;
        }

        float alpha() {
            double prog = timeAlive / life;
            double ret;
            if (prog < 0.2f) {
                ret = prog / 0.2f;
            } else if (prog < 0.5f) {
                ret = 1;
            } else {
                ret = 1 - (prog - 0.5f) / 0.5f;
            }
            return (float) ret;
        }

        float realSize() {
            return (float) (size + timeAlive * 20);
        }
    }

    private double lastFrameTime = currentTime();

    private final LinkedList<Ripple> rippleList = new LinkedList<>();

    private static LegacyShaderProgram shader;
    private static Identifier texture;

    public WaveEffectUI(float maxAlpha, float avgSize, float intensity) {
        this.maxAlpha = maxAlpha;
        this.avgSize = avgSize;
        this.intensity = intensity;
    }

    public void onFrame(float width, float height) {
        double timeStamp = currentTime();
        double deltaTime = timeStamp - lastFrameTime;

        update(deltaTime, width, height);

        RenderUtils.pushTextureState();
        render(width, height);
        RenderUtils.popTextureState();

        lastFrameTime = timeStamp;
    }

    private void update(double deltaTime, float width, float height) {
        // Update existing ripples
        {
            Iterator<Ripple> iter = rippleList.iterator();
            while (iter.hasNext()) {
                Ripple ripple = iter.next();

                ripple.timeAlive += deltaTime;

                if (ripple.timeAlive >= ripple.life) {
                    iter.remove();
                }
            }
        }

        // Spawn new ripples
        if (RandUtils.nextFloat() < deltaTime * intensity) {
            float r_size = RandUtils.rangef(0.8f, 1.2f) * avgSize;
            float r_life = RandUtils.rangef(1.5f, 2.5f);
            float posX = RandUtils.nextFloat() * width;
            float posY = RandUtils.nextFloat() * height;

            Ripple ripple = new Ripple(r_life, posX, posY, 0, r_size);
            rippleList.add(ripple);
        }
    }

    private void render(float width, float height) {
        if (!rippleList.isEmpty()) {
            LegacyShaderProgram program = shader();
            int id = program.getProgramID();

            // The material's settings (vm_wave.glsl; RenderStates#apply: alpha test always passing)
            glEnable(GL_ALPHA_TEST);
            glAlphaFunc(GL_ALWAYS, 0.1f);
            glDepthFunc(GL_ALWAYS);
            glDepthMask(false);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            bindTexture(texture());

            program.useProgram();
            GL20.glUniform2f(GL20.glGetUniformLocation(id, "screenSize"), width, height);
            GL20.glUniform1i(GL20.glGetUniformLocation(id, "tex"), 0);
            int locOffset = GL20.glGetUniformLocation(id, "offset"),
                locSize = GL20.glGetUniformLocation(id, "size"),
                locAlpha = GL20.glGetUniformLocation(id, "alpha");

            for (Ripple ripple : rippleList) {
                GL20.glUniform2f(locOffset, ripple.posX, ripple.posY);
                GL20.glUniform1f(locSize, ripple.realSize());
                GL20.glUniform1f(locAlpha, maxAlpha * ripple.alpha());

                // The mesh's triangles (3, 2, 0) and (2, 1, 0) as one quad, same winding
                glBegin(GL_QUADS);
                glTexCoord2d(0, 0);
                glVertex3d(-0.5, -0.5, 0);
                glTexCoord2d(1, 0);
                glVertex3d(0.5, -0.5, 0);
                glTexCoord2d(1, 1);
                glVertex3d(0.5, 0.5, 0);
                glTexCoord2d(0, 1);
                glVertex3d(-0.5, 0.5, 0);
                glEnd();
            }

            GL20.glUseProgram(0);
        }

        glEnable(GL_ALPHA_TEST);
        glDepthMask(true);
        glDepthFunc(GL_LEQUAL);
        glAlphaFunc(GL_GREATER, 0.1f);
    }

    private static LegacyShaderProgram shader() {
        if (shader == null) {
            shader = new LegacyShaderProgram();
            shader.linkShader(Resources.getShader("vm_wave_port.vert"), GL20.GL_VERTEX_SHADER);
            shader.linkShader(Resources.getShader("vm_wave_port.frag"), GL20.GL_FRAGMENT_SHADER);
            shader.compile();
        }
        return shader;
    }

    /** Texture2D.load(glow_circle, new TextureImportSettings(FilterMode.Blinear, WrapMode.Clamp)) */
    private static Identifier texture() {
        if (texture == null) {
            Identifier id = Identifier.of("academy", "dynamic/vm_wave_glow_circle");
            try (InputStream in = ResourceUtils.getResourceStream(Resources.getTexture("effects/glow_circle"))) {
                NativeImageBackedTexture tex = new NativeImageBackedTexture(NativeImage.read(in));
                tex.setFilter(true, false); // binds it
                GlStateManager._texParameter(GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                GlStateManager._texParameter(GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            texture = id;
        }
        return texture;
    }

    private double currentTime() {
        return GameTimer.getTime();
    }

}
