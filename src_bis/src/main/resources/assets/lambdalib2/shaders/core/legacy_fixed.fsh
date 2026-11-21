#version 150

// See legacy_fixed.vsh. AlphaFunc / AlphaRef: the alpha test (glAlphaFunc; AlphaFunc is the GL function, 0 when
// GL_ALPHA_TEST is disabled).

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform int LegacyFlags;
uniform int AlphaFunc;
uniform float AlphaRef;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// linear_fog of 1.21's fog.glsl
vec4 linear_fog(vec4 inColor, float vertexDistance, float fogStart, float fogEnd, vec4 fogColor) {
    if (vertexDistance <= fogStart) {
        return inColor;
    }

    float fogValue = vertexDistance < fogEnd ? smoothstep(fogStart, fogEnd, vertexDistance) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

// glAlphaFunc's comparison
bool alpha_pass(float a, int func, float ref) {
    if (func == 512) return false;     // GL_NEVER
    if (func == 513) return a < ref;   // GL_LESS
    if (func == 514) return a == ref;  // GL_EQUAL
    if (func == 515) return a <= ref;  // GL_LEQUAL
    if (func == 516) return a > ref;   // GL_GREATER
    if (func == 517) return a != ref;  // GL_NOTEQUAL
    if (func == 518) return a >= ref;  // GL_GEQUAL
    return true;                       // GL_ALWAYS, or no alpha test
}

void main() {
    vec4 color = vertexColor;
    if ((LegacyFlags & 1) != 0) {
        color = texture(Sampler0, texCoord0) * color;
    }
    color *= ColorModulator;
    if (!alpha_pass(color.a, AlphaFunc, AlphaRef)) {
        discard;
    }
    if ((LegacyFlags & 8) != 0) {
        color = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
    }
    fragColor = color;
}
