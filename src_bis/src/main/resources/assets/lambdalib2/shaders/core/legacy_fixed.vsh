#version 150

// Fixed function pipeline of 1.12 for the GL11 emulation of LambdaLib2: GL_LIGHTING (the two lights of
// RenderHelper#enableStandardItemLighting), the lightmap (texture unit 1) and GL_FOG.
// LegacyFlags: 1 = GL_TEXTURE_2D, 2 = GL_LIGHTING, 4 = lightmap, 8 = GL_FOG.

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

uniform int LegacyFlags;
uniform vec3 LegacyLight0;
uniform vec3 LegacyLight1;
uniform vec2 LightmapUV;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

// fog_distance of 1.21's fog.glsl
float fog_distance(vec3 pos, int shape) {
    if (shape == 0) {
        return length(pos);
    } else {
        float distXZ = length(pos.xz);
        float distY = abs(pos.y);
        return max(distXZ, distY);
    }
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexDistance = fog_distance(Position, FogShape);

    vec4 color = Color;
    if ((LegacyFlags & 2) != 0) {
        // GL_COLOR_MATERIAL (ambient and diffuse = the vertex color), light model ambient 0.4, two directional lights
        // of diffuse 0.6 (minecraft_mix_light of 1.21's light.glsl is the same equation)
        float light0 = max(0.0, dot(LegacyLight0, Normal));
        float light1 = max(0.0, dot(LegacyLight1, Normal));
        float lightAccum = min(1.0, (light0 + light1) * 0.6 + 0.4);
        color = vec4(color.rgb * lightAccum, color.a);
    }
    if ((LegacyFlags & 4) != 0) {
        // Texture unit 1: 1.12 sampled the lightmap at (coordinates + 8) / 256 (EntityRenderer#enableLightmap's
        // texture matrix), with linear filtering
        color *= texture(Sampler2, (LightmapUV + 8.0) / 256.0);
    }
    vertexColor = color;
    texCoord0 = UV0;
}
