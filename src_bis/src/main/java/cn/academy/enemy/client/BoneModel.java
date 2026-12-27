package cn.academy.enemy.client;

import cn.academy.AcademyCraft;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A detailed model made of bones (client only): a skeleton (bones with their parent and pivot) and its parts (quads
 * of one bone in one material), read from assets/academy/models/entity/&lt;name&gt;.bin. The models are generated from the
 * designs by scripts (tools/hsps15, tools/baba); vertices are relative to the pivot of their bone, with texture
 * coordinates (the camouflage of the HsPS-15). The renderers pose the bones every frame and draw the parts.
 */
public final class BoneModel {

    /** Floats per vertex: position, normal, texture coordinates. */
    public static final int STRIDE = 8;

    /** Quads of one bone in one material; detail: a small part, skipped from afar. */
    public record Part(int bone, int material, boolean detail, float[] vertices) {}

    public final String[] names;
    public final int[] parents;
    public final Vector3f[] pivots;
    public final Part[] parts;

    private BoneModel(String[] names, int[] parents, Vector3f[] pivots, Part[] parts) {
        this.names = names;
        this.parents = parents;
        this.pivots = pivots;
        this.parts = parts;
    }

    public int bone(String name) {
        for (int i = 0; i < names.length; ++i) {
            if (names[i].equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("No bone " + name + " in the model");
    }

    /** The pivot of bone a relative to the pivot of bone b. */
    public Vector3f rel(int a, int b) {
        return new Vector3f(pivots[a]).sub(pivots[b]);
    }

    private static final Map<String, BoneModel> cache = new HashMap<>();
    private static final Set<String> failed = new HashSet<>();

    /** The model models/entity/&lt;name&gt;.bin, read on first use (null if it could not be read). */
    public static BoneModel get(String name) {
        BoneModel m = cache.get(name);
        if (m == null && !failed.contains(name)) {
            Identifier id = AcademyCraft.id("models/entity/" + name + ".bin");
            try {
                m = read(id);
                cache.put(name, m);
            } catch (IOException | RuntimeException ex) {
                failed.add(name);
                AcademyCraft.log.error("Could not read the model " + id, ex);
            }
        }
        return m;
    }

    private static BoneModel read(Identifier id) throws IOException {
        Optional<Resource> res = MinecraftClient.getInstance().getResourceManager().getResource(id);
        if (res.isEmpty()) {
            throw new IOException("missing resource");
        }
        try (InputStream raw = res.get().getInputStream();
             DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 1 << 16))) {
            if (in.readInt() != 0x48535053) { // 'HSPS'
                throw new IOException("not a bone model");
            }
            int version = in.readInt();
            if (version != 2) {
                throw new IOException("unsupported version " + version);
            }
            int nb = in.readInt();
            String[] names = new String[nb];
            int[] parents = new int[nb];
            Vector3f[] pivots = new Vector3f[nb];
            for (int i = 0; i < nb; ++i) {
                names[i] = in.readUTF();
                parents[i] = in.readInt();
                pivots[i] = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
            }
            int np = in.readInt();
            Part[] parts = new Part[np];
            for (int i = 0; i < np; ++i) {
                int bone = in.readInt(), material = in.readInt(), flags = in.readInt(), nv = in.readInt();
                if (bone < 0 || bone >= nb || nv % 4 != 0) {
                    throw new IOException("corrupt part " + i);
                }
                float[] v = new float[nv * STRIDE];
                for (int k = 0; k < v.length; ++k) {
                    v[k] = in.readFloat();
                }
                parts[i] = new Part(bone, material, (flags & 1) != 0, v);
            }
            return new BoneModel(names, parents, pivots, parts);
        }
    }

    /** Which parts a draw call takes. */
    public interface MaterialFilter {
        boolean test(int material);
    }

    /**
     * Draws the parts of the model whose material passes the filter, each bone at its matrix w (bones without one are
     * skipped), colored per material (colors[material] = {r, g, b}); textured: the parts' own texture coordinates,
     * otherwise the middle of the (white) texture.
     */
    public void draw(MatrixStack ms, Matrix4f[] w, VertexConsumer vc, float[][] colors, MaterialFilter filter,
                     boolean textured, boolean details, int light, int overlay) {
        draw(ms, w, vc, colors, filter, textured, details, light, overlay, false);
    }

    /** The same for what shines by itself: as bright from every side. */
    public void shine(MatrixStack ms, Matrix4f[] w, VertexConsumer vc, float[][] colors, MaterialFilter filter, boolean textured, boolean details) {
        draw(ms, w, vc, colors, filter, textured, details, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, true);
    }

    private void draw(MatrixStack ms, Matrix4f[] w, VertexConsumer vc, float[][] colors, MaterialFilter filter,
                      boolean textured, boolean details, int light, int overlay, boolean shines) {
        for (Part part : parts) {
            if (!filter.test(part.material()) || part.detail() && !details || w[part.bone()] == null) {
                continue;
            }
            float[] c = colors[part.material()];
            float[] v = part.vertices();
            ms.push();
            ms.multiplyPositionMatrix(w[part.bone()]);
            MatrixStack.Entry en = ms.peek();
            for (int k = 0; k < v.length; k += STRIDE) {
                vc.vertex(en, v[k], v[k + 1], v[k + 2]).color(c[0], c[1], c[2], 1f)
                        .texture(textured ? v[k + 6] : 0.5f, textured ? v[k + 7] : 0.5f).overlay(overlay).light(light);
                if (shines) {   // the two lights of the game come from above
                    vc.normal(0, 1, 0);
                } else {
                    vc.normal(en, v[k + 3], v[k + 4], v[k + 5]);
                }
            }
            ms.pop();
        }
    }

}
