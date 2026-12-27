#version 150

// Mental Out, Exterior (not part of the original mod; POWER_DESIGN.md § 11, 3A): behind the wave front, what is seen
// turns into a low-contrast negative, (1 - c) 0.30 + 0.36 (luminance 92 to 168), mixed in linear light over the last
// 0.8 block before the front. The sky is left as it is. Sampler0: the screen, Sampler1: its depth. InvViewProj: the
// inverse of the projection times the view (camera relative); CenterRel: the caster's feet from the camera; Front: the
// front's radius (blocks); Strength: the negative held, then fading. HandBand >= 0: the hand's pass, the whole hand at
// that band (its depth is its own).

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform mat4 InvViewProj;
uniform vec3 CenterRel;
uniform float Front;
uniform float Strength;
uniform float HandBand;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 c = texture(Sampler0, texCoord);
    float depth = texture(Sampler1, texCoord).r;
    if (depth >= 1.0) {
        fragColor = c;
        return;
    }
    float band;
    if (HandBand >= 0.0) {
        band = HandBand;
    } else {
        vec4 p = InvViewProj * vec4(vec3(texCoord, depth) * 2.0 - 1.0, 1.0);
        float d = length(p.xyz / p.w - CenterRel);
        band = clamp((Front - d) / 0.8, 0.0, 1.0) * Strength;
    }
    vec3 neg = (1.0 - c.rgb) * 0.30 + 0.36;
    vec3 lin = mix(pow(c.rgb, vec3(2.2)), pow(neg, vec3(2.2)), band);
    fragColor = vec4(pow(lin, vec3(1.0 / 2.2)), c.a);
}
