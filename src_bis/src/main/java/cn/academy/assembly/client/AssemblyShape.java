package cn.academy.assembly.client;

import cn.academy.Resources;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * An object while the Precision Assembly Unit makes it (client only, see ASSEMBLY_UNIT.md): the faces of the model of its item,
 * standing on the turntable, in front of the player. It is made from the bottom to the top: what is made, still hot at its edge,
 * and above it the hologram of the rest.
 */
public final class AssemblyShape {

    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");

    /** Floats per vertex: position, normal, texture coordinates. */
    public static final int STRIDE = 8;
    private static final int QUAD = STRIDE * 4, SLICES = 32;
    /** What was just made still shines, on that height. */
    private static final float HOT = 0.09f;

    private final Identifier texture;
    private final float[] v;
    /** Its size: at most 1 high, at most 1 wide or deep. */
    public final float height, width, depth;
    /** How far it goes on both sides of its middle (along x), by height. */
    private final float[] left = new float[SLICES], right = new float[SLICES];

    private static final Map<Item, Optional<AssemblyShape>> SHAPES = new HashMap<>();

    /** @param vertices its quads (four vertices of STRIDE floats each), in any space with +y up, its front toward +z */
    public AssemblyShape(Identifier texture, float[] vertices) {
        this.texture = texture;
        v = vertices;
        float[] lo = { Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE }, hi = { -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE };
        for (int i = 0; i < v.length; i += STRIDE) {
            for (int k = 0; k < 3; ++k) {
                lo[k] = Math.min(lo[k], v[i + k]);
                hi[k] = Math.max(hi[k], v[i + k]);
            }
        }
        float w = Math.max(1e-4f, Math.max(hi[0] - lo[0], hi[2] - lo[2])), h = Math.max(1e-4f, hi[1] - lo[1]), scale = Math.min(1 / w, 1 / h);
        for (int i = 0; i < v.length; i += STRIDE) {
            v[i] = (v[i] - (lo[0] + hi[0]) / 2) * scale;
            v[i + 1] = (v[i + 1] - lo[1]) * scale;
            v[i + 2] = (v[i + 2] - (lo[2] + hi[2]) / 2) * scale;
        }
        width = w * scale;
        height = h * scale;
        depth = (hi[2] - lo[2]) * scale;
        // its sides: from the faces that look up, down, left or right (those of its front are larger than what is seen of them)
        Arrays.fill(left, 1);
        Arrays.fill(right, -1);
        for (int q = 0; q < v.length; q += QUAD) {
            if (Math.abs(v[q + 5]) > 0.9f) {
                continue;
            }
            float y0 = lowest(q), y1 = highest(q);
            for (int s = MathHelper.clamp((int) (y0 / height * SLICES), 0, SLICES - 1);
                 s <= MathHelper.clamp((int) (y1 / height * SLICES - 1e-3f), 0, SLICES - 1); ++s) {
                for (int k = 0; k < 4; ++k) {
                    left[s] = Math.min(left[s], v[q + k * STRIDE]);
                    right[s] = Math.max(right[s], v[q + k * STRIDE]);
                }
            }
        }
        int first = 0;   // (the empty slices take the sides of the nearest one under them, those at its foot the first one)
        while (first < SLICES && left[first] > right[first]) {
            ++first;
        }
        for (int s = 0; s < SLICES; ++s) {
            if (left[s] > right[s]) {
                int from = s < first ? first : s - 1;
                left[s] = from < SLICES ? left[from] : -width / 2;
                right[s] = from < SLICES ? right[from] : width / 2;
            }
        }
    }

    /** The shape of an item (null: its model has no faces, something else draws it). */
    @Nullable
    static AssemblyShape of(ItemStack stack) {
        return SHAPES.computeIfAbsent(stack.getItem(), i -> Optional.ofNullable(take(stack))).orElse(null);
    }

    /** The models were loaded again. */
    static void forget() {
        SHAPES.clear();
    }

    /** Gives its shape to an item (the pictures drawn without the game: tools/offline). */
    public static void put(Item item, AssemblyShape shape) {
        SHAPES.put(item, Optional.of(shape));
    }

    @Nullable
    private static AssemblyShape take(ItemStack stack) {
        BakedModel model = MinecraftClient.getInstance().getItemRenderer().getModel(stack, null, null, 0);
        if (model.isBuiltin()) {
            return null;
        }
        List<BakedQuad> quads = new ArrayList<>();
        Random random = Random.create(42);
        for (Direction d : Direction.values()) {
            quads.addAll(model.getQuads(null, d, random));
        }
        quads.addAll(model.getQuads(null, null, random));
        if (quads.isEmpty()) {
            return null;
        }
        float[] v = new float[quads.size() * QUAD];
        int n = 0;
        for (BakedQuad q : quads) {
            int[] data = q.getVertexData();
            Vec3i normal = q.getFace().getVector();
            for (int k = 0; k < 4; ++k) {
                int at = k * (data.length / 4);
                for (int i = 0; i < 3; ++i) {
                    v[n + i] = Float.intBitsToFloat(data[at + i]);
                }
                v[n + 3] = normal.getX();
                v[n + 4] = normal.getY();
                v[n + 5] = normal.getZ();
                v[n + 6] = Float.intBitsToFloat(data[at + 4]);
                v[n + 7] = Float.intBitsToFloat(data[at + 5]);
                n += STRIDE;
            }
        }
        return new AssemblyShape(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, v);
    }

    /** Its side at a part of its height: side -1, or 1 (along x, from its middle). */
    float edge(float part, int side) {
        return (side < 0 ? left : right)[MathHelper.clamp((int) (part * SLICES), 0, SLICES - 1)];
    }

    private float lowest(int q) {
        return Math.min(Math.min(v[q + 1], v[q + STRIDE + 1]), Math.min(v[q + 2 * STRIDE + 1], v[q + 3 * STRIDE + 1]));
    }

    private float highest(int q) {
        return Math.max(Math.max(v[q + 1], v[q + STRIDE + 1]), Math.max(v[q + 2 * STRIDE + 1], v[q + 3 * STRIDE + 1]));
    }

    /**
     * Draws it standing on the origin.
     *
     * @param made  how much of its height is made
     * @param ghost how visible the hologram of the rest is
     */
    void draw(MatrixStack ms, VertexConsumerProvider vcp, int light, float made, float ghost) {
        MatrixStack.Entry en = ms.peek();
        float cut = made >= 1 ? 1e6f : made * height;
        if (made > 0) {
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(texture));
            float[][] out = new float[6][];
            for (int q = 0; q < v.length; q += QUAD) {
                if (lowest(q) >= cut) {
                    continue;
                }
                // cut in two: what is cold, what is still hot
                for (int hot = 0; hot < 2; ++hot) {
                    int n = between(q, hot == 0 ? -1 : cut - HOT, hot == 0 ? cut - HOT : cut, out);
                    for (int k = 1; k + 1 < n; k += 2) {
                        made(en, vc, out[0], cut, light);
                        made(en, vc, out[k], cut, light);
                        made(en, vc, out[k + 1], cut, light);
                        made(en, vc, out[Math.min(k + 2, n - 1)], cut, light);
                    }
                }
            }
        }
        if (ghost > 0.01f && made < 1) {
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(texture));
            float[][] out = new float[6][];
            for (int q = 0; q < v.length; q += QUAD) {
                int n = between(q, cut, 1e6f, out);
                for (int k = 1; k + 1 < n; k += 2) {
                    for (int c : new int[] { 0, k, k + 1, Math.min(k + 2, n - 1) }) {
                        float[] p = out[c];
                        vc.vertex(en, p[0], p[1], p[2]).color(0.40f, 0.88f, 1, 0.42f * ghost).texture(p[6], p[7]).overlay(OverlayTexture.DEFAULT_UV)
                                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, 0, 1, 0);
                    }
                }
            }
        }
    }

    /** The part of a quad between two heights: how many corners it has (0: none). */
    private int between(int q, float from, float to, float[][] out) {
        float[][] a = new float[8][], b = new float[8][];
        for (int k = 0; k < 4; ++k) {
            a[k] = Arrays.copyOfRange(v, q + k * STRIDE, q + (k + 1) * STRIDE);
        }
        int n = clip(a, 4, to, 1, b);
        n = clip(b, n, from, -1, a);
        n = Math.min(n, out.length);
        System.arraycopy(a, 0, out, 0, n);
        return n < 3 ? 0 : n;
    }

    /** Keeps what is under a height (side 1), or above (-1). */
    private static int clip(float[][] in, int count, float at, int side, float[][] out) {
        int n = 0;
        for (int k = 0; k < count; ++k) {
            float[] a = in[k], b = in[(k + 1) % count];
            boolean ia = a[1] * side <= at * side, ib = b[1] * side <= at * side;
            if (ia) {
                out[n++] = a;
            }
            if (ia != ib) {
                float t = (at - a[1]) / (b[1] - a[1]);
                float[] c = new float[STRIDE];
                for (int i = 0; i < STRIDE; ++i) {
                    c[i] = a[i] + (b[i] - a[i]) * t;
                }
                out[n++] = c;
            }
        }
        return n;
    }

    /** A corner of what is made: the closer to the top, the hotter; the ring of light above it lights all its sides. */
    private static void made(MatrixStack.Entry en, VertexConsumer vc, float[] p, float cut, int light) {
        float k = 0.85f * MathHelper.clamp(1 - (cut - p[1]) / HOT, 0, 1);
        int at = k <= 0 ? light : LightmapTextureManager.pack((int) MathHelper.lerp(k, LightmapTextureManager.getBlockLightCoordinates(light), 15),
                LightmapTextureManager.getSkyLightCoordinates(light));
        vc.vertex(en, p[0], p[1], p[2]).color(1 - 0.4f * k, 1 - 0.04f * k, 1, 1).texture(p[6], p[7]).overlay(OverlayTexture.DEFAULT_UV).light(at)
                .normal(en, 0.8f * p[3], 0.8f * p[4] + 0.6f, 0.8f * p[5]);
    }

}
