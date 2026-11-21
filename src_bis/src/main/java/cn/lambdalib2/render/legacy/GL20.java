package cn.lambdalib2.render.legacy;

import java.nio.FloatBuffer;

/**
 * Emulation layer over org.lwjgl.opengl.GL20 for the original code (client only).
 * <p>
 * Programs are real GL programs (see {@link LegacyShaderProgram}); {@link #glUseProgram(int)} also records the program
 * so that the {@link GL11} immediate mode draws with it (with the 1.21 matrices as uniforms).
 */
public final class GL20 {

    private GL20() {}

    public static final int
        GL_FRAGMENT_SHADER = 0x8B30,
        GL_VERTEX_SHADER = 0x8B31,
        GL_COMPILE_STATUS = 0x8B81,
        GL_LINK_STATUS = 0x8B82,
        GL_INFO_LOG_LENGTH = 0x8B84;

    public static void glUseProgram(int program) {
        GL11.setCurrentProgram(program);
        org.lwjgl.opengl.GL20.glUseProgram(program);
    }

    public static int glGetUniformLocation(int program, CharSequence name) {
        return org.lwjgl.opengl.GL20.glGetUniformLocation(program, name);
    }

    public static void glUniform1i(int location, int v0) {
        org.lwjgl.opengl.GL20.glUniform1i(location, v0);
    }

    public static void glUniform1f(int location, float v0) {
        org.lwjgl.opengl.GL20.glUniform1f(location, v0);
    }

    public static void glUniform2f(int location, float v0, float v1) {
        org.lwjgl.opengl.GL20.glUniform2f(location, v0, v1);
    }

    public static void glUniform3f(int location, float v0, float v1, float v2) {
        org.lwjgl.opengl.GL20.glUniform3f(location, v0, v1, v2);
    }

    public static void glUniform4f(int location, float v0, float v1, float v2, float v3) {
        org.lwjgl.opengl.GL20.glUniform4f(location, v0, v1, v2, v3);
    }

    public static void glUniformMatrix4(int location, boolean transpose, FloatBuffer matrices) {
        org.lwjgl.opengl.GL20.glUniformMatrix4fv(location, transpose, matrices);
    }
}
