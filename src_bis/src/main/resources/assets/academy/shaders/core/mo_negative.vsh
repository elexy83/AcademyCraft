#version 150

// Mental Out, Exterior (not part of the original mod): a quad over the whole screen (ExteriorNegative).

in vec3 Position;

out vec2 texCoord;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    texCoord = Position.xy * 0.5 + 0.5;
}
