#version 120

// Vertex stage of vm_wave.glsl (LambdaLib2's ShaderScript), as a legacy program: the per-instance attributes
// (offset, size, alpha) are uniforms set for every ripple.

uniform vec2 screenSize;

uniform vec2 offset;
uniform float size;
uniform float alpha;

varying float v_alpha;
varying vec2 v_uv;

void main() {
    vec2 vertexPos = gl_Vertex.xy;
    vec2 pos = (vertexPos * size) + offset;

    gl_Position = vec4(pos / screenSize - vec2(0.5), 0, 1);

    v_alpha = alpha;
    v_uv = gl_MultiTexCoord0.xy;
}
