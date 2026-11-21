package cn.lambdalib2.render.legacy;

import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/**
 * The core shader of the {@link GL11} emulation's fixed function draws (client only): 1.12's GL_LIGHTING, lightmap,
 * GL_FOG and alpha test (assets/lambdalib2/shaders/core/legacy_fixed). Registered by LambdaLib2Client; until the
 * shaders are loaded the emulation draws with the vanilla position(+texture)+color shaders.
 */
public final class LegacyFixedShader {

    private LegacyFixedShader() {}

    static final int FLAG_TEXTURE = 1, FLAG_LIGHTING = 2, FLAG_LIGHTMAP = 4, FLAG_FOG = 8;

    static ShaderProgram program;
    private static GlUniform flags, light0, light1, lightmapUV, alphaFunc, alphaRef;

    public static void register() {
        CoreShaderRegistrationCallback.EVENT.register(context ->
            context.register(Identifier.of("lambdalib2", "legacy_fixed"), VertexFormats.POSITION_TEXTURE_COLOR_NORMAL,
                p -> {
                    program = p;
                    flags = p.getUniform("LegacyFlags");
                    light0 = p.getUniform("LegacyLight0");
                    light1 = p.getUniform("LegacyLight1");
                    lightmapUV = p.getUniform("LightmapUV");
                    alphaFunc = p.getUniform("AlphaFunc");
                    alphaRef = p.getUniform("AlphaRef");
                }));
    }

    static boolean available() {
        return program != null;
    }

    static void setUniforms(int legacyFlags, Vector3f l0, Vector3f l1, float lightmapU, float lightmapV,
                            int alphaFunction, float alphaReference) {
        if (alphaFunc != null) alphaFunc.set(alphaFunction);
        if (alphaRef != null) alphaRef.set(alphaReference);
        if (flags != null) flags.set(legacyFlags);
        if (l0 != null && light0 != null) light0.set(l0.x, l0.y, l0.z);
        if (l1 != null && light1 != null) light1.set(l1.x, l1.y, l1.z);
        if (lightmapUV != null) lightmapUV.set(lightmapU, lightmapV);
    }

}
