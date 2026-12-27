package cn.academy.client.render.util;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Cloth computed every frame over the player model and drawn as a grid of quads, both faces, a color per cell (client
 * only): Kuroyoru's coat, the rogue espers' coat tails and skirt. Its points are in pixels: x to the left of the one who
 * wears it, y up from the feet, z in front; the matrices are those of a part of the model whose origin is at the height
 * neck (24 for the torso or the head, which turn around the neck). Draw it with a white texture: the colors are the
 * vertices'.
 */
public final class ClothMesh {

    /** The points of a panel: u across, v down (0 to 1). */
    public interface Shape {
        void at(float u, float v, float[] out);
    }

    /** The middle of what a cell wraps (its center, its row): its outer face is turned away from there. */
    public interface Inside {
        void at(float x, float y, float z, int j, float[] out);
    }

    /** The color of the cell of column i and row j: 0xRRGGBB. */
    public interface Paint {
        int at(int i, int j);
    }

    private ClothMesh() {
    }

    // ---- Where the parts of the model are

    public static Matrix3f rotation(ModelPart p) {
        return new Matrix3f().rotationZYX(p.roll, p.yaw, p.pitch);
    }

    /** A point of a part of the model (its pixels), in the model's space (pixels). */
    public static Vector3f onPart(ModelPart p, float x, float y, float z) {
        return rotation(p).transform(new Vector3f(x, y, z)).add(p.pivotX, p.pivotY, p.pivotZ);
    }

    /** A point of the model's space in the space of the torso (x to the left, y up from the feet, z in front). */
    public static Vector3f onTorso(ModelPart body, Vector3f m) {
        Vector3f q = rotation(body).transpose().transform(new Vector3f(m.x - body.pivotX, m.y - body.pivotY, m.z - body.pivotZ));
        return new Vector3f(q.x, 24 - q.y, -q.z);
    }

    // ---- Drawing

    private static float[] points = new float[0], normals = new float[0];   // scratch (the render thread only)

    /**
     * A panel of nu by nv cells, both faces: outside (turned away from inside) and its lining. flat: each cell lit as a flat
     * face (folds, pleats), else smooth.
     */
    public static void draw(MatrixStack.Entry en, VertexConsumer vc, int light, int overlay, Shape fn, int nu, int nv,
                            Inside inside, Paint outside, Paint lining, float neck, boolean flat) {
        int w = nv + 1, n = (nu + 1) * w * 3;
        if (points.length < n) {
            points = new float[n];
            normals = new float[n];
        }
        float[] P = points, N = normals, p = new float[3];
        for (int i = 0; i <= nu; ++i) {
            for (int j = 0; j <= nv; ++j) {
                fn.at(i / (float) nu, j / (float) nv, p);
                int o = (i * w + j) * 3;
                for (int k = 0; k < 3; ++k) {
                    P[o + k] = p[k];
                    N[o + k] = 0;
                }
            }
        }
        byte[] faces = new byte[nu * nv];   // 0: nothing there, 1, 2: turned the other way
        float[] flatN = flat ? new float[nu * nv * 3] : null;
        int[] q = new int[4];
        for (int i = 0; i < nu; ++i) {
            for (int j = 0; j < nv; ++j) {
                corners(i, j, w, q);
                float ax = P[q[2]] - P[q[0]], ay = P[q[2] + 1] - P[q[0] + 1], az = P[q[2] + 2] - P[q[0] + 2];
                float bx = P[q[3]] - P[q[1]], by = P[q[3] + 1] - P[q[1] + 1], bz = P[q[3] + 2] - P[q[1] + 2];
                float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                float l = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
                if (l < 1e-5f) {
                    continue;
                }
                float cx = 0, cy = 0, cz = 0;
                for (int k : q) {
                    cx += P[k] / 4;
                    cy += P[k + 1] / 4;
                    cz += P[k + 2] / 4;
                }
                inside.at(cx, cy, cz, j, p);
                boolean flip = nx * (cx - p[0]) + ny * (cy - p[1]) + nz * (cz - p[2]) < 0;
                l = flip ? -l : l;
                nx /= l;
                ny /= l;
                nz /= l;
                faces[i * nv + j] = (byte) (flip ? 2 : 1);
                if (flat) {
                    int c = (i * nv + j) * 3;
                    flatN[c] = nx;
                    flatN[c + 1] = ny;
                    flatN[c + 2] = nz;
                } else {
                    for (int k : q) {
                        N[k] += nx;
                        N[k + 1] += ny;
                        N[k + 2] += nz;
                    }
                }
            }
        }
        for (int i = 0; i < nu; ++i) {
            for (int j = 0; j < nv; ++j) {
                int f = faces[i * nv + j];
                if (f == 0) {
                    continue;
                }
                corners(i, j, w, q);
                for (int face = 0; face < 2; ++face) {   // outside, then inside: the other way round
                    boolean reverse = (f == 2) != (face == 1);
                    float s = face == 0 ? 1 : -1;
                    int c = (face == 0 ? outside : lining).at(i, j);
                    int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    for (int k = 0; k < 4; ++k) {
                        int a = q[reverse ? 3 - k : k];
                        float[] src = flat ? flatN : N;
                        int at = flat ? (i * nv + j) * 3 : a;
                        float nx = src[at], ny = src[at + 1], nz = src[at + 2];
                        float l = s / Math.max(1e-4f, MathHelper.sqrt(nx * nx + ny * ny + nz * nz));
                        nx *= l;
                        ny *= l;
                        nz *= l;
                        vc.vertex(en, (P[a] + nx * 0.04f) / 16, (neck - P[a + 1] - ny * 0.04f) / 16, -(P[a + 2] + nz * 0.04f) / 16)
                                .color(r, g, b, 255).texture(0.5f, 0.5f).overlay(overlay).light(light)
                                .normal(en, nx, -ny, -nz);
                    }
                }
            }
        }
    }

    private static void corners(int i, int j, int w, int[] q) {
        q[0] = (i * w + j) * 3;
        q[1] = ((i + 1) * w + j) * 3;
        q[2] = ((i + 1) * w + j + 1) * 3;
        q[3] = (i * w + j + 1) * 3;
    }

}
