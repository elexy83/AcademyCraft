package cn.lambdalib2.render.legacy;

import org.joml.Matrix4f;

/**
 * Emulation of the org.lwjgl.util.glu.GLU calls used by the original code (client only): they multiply the current
 * matrix of {@link GL11} (the projection in GL_PROJECTION mode).
 */
public final class GLU {

    private GLU() {}

    public static void gluPerspective(float fovy, float aspect, float zNear, float zFar) {
        GL11.glMultMatrix(new Matrix4f().perspective((float) Math.toRadians(fovy), aspect, zNear, zFar));
    }

}
