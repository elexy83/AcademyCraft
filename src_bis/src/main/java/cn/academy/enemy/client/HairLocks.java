package cn.academy.enemy.client;

import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.util.math.MathHelper;

/**
 * Long hair on a player model (client only): locks made of boxes hanging from the head, each box from the end of the one
 * before; they hang straight down, fly back when she runs, swing with her steps. The boxes are painted on the skin, where
 * the player model uses nothing. tools/esper/esper_girls.py (swing) and tools/kuroyoru/kuroyoru_look.py (hang) preview the
 * same: change them too.
 */
public final class HairLocks {

    /**
     * A box of a lock: its size, its net in the skin, how much it is inflated, how it is bent from the one before (pitch:
     * backward, roll: to her right).
     */
    public record Seg(int w, int h, int d, int u, int v, float inflate, float pitch, float roll) {}

    /**
     * A lock hanging from the head at a point (pixels from the neck: to her left, down, back), how much it moves (0:
     * rigid), its scale, its boxes, each hanging from the end of the one before.
     */
    public record Lock(float x, float y, float z, float sway, float sx, float sy, float sz, Seg... segs) {

        public Lock(float x, float y, float z, float sway, Seg... segs) {
            this(x, y, z, sway, 1, 1, 1, segs);
        }

    }

    private final Lock[] locks;
    private final ModelPart[][] parts;
    private final ModelPart head;

    /** The locks of a model built with addTo. */
    public HairLocks(ModelPart head, Lock[] locks) {
        this.head = head;
        this.locks = locks;
        parts = new ModelPart[locks.length][];
        for (int n = 0; n < locks.length; ++n) {
            parts[n] = new ModelPart[locks[n].segs.length];
            ModelPart p = head;
            for (int k = 0; k < parts[n].length; ++k) {
                parts[n][k] = p = p.getChild(name(n, k));
            }
            parts[n][0].xScale = locks[n].sx;
            parts[n][0].yScale = locks[n].sy;
            parts[n][0].zScale = locks[n].sz;
        }
    }

    /** Adds the boxes of the locks to the head of a model being made. */
    public static void addTo(ModelPartData head, Lock[] locks) {
        for (int n = 0; n < locks.length; ++n) {
            Lock l = locks[n];
            ModelPartData p = head;
            for (int k = 0; k < l.segs.length; ++k) {
                Seg s = l.segs[k];
                p = p.addChild(name(n, k), ModelPartBuilder.create().uv(s.u, s.v)
                                .cuboid(-s.w / 2f, 0, -s.d / 2f, s.w, s.h, s.d, new Dilation(s.inflate)),
                        k == 0 ? ModelTransform.of(l.x, l.y, l.z, s.pitch, 0, s.roll)
                                : ModelTransform.of(0, l.segs[k - 1].h, 0, s.pitch, 0, s.roll));
            }
        }
    }

    private static String name(int lock, int seg) {
        return "lock_" + lock + "_" + seg;
    }

    /** Shows or hides a lock. */
    public void show(int lock, boolean visible) {
        parts[lock][0].visible = visible;
    }

    /**
     * Moves her hair: it hangs straight down when her head tilts (what is behind it stays out of her back, what is in front
     * of it out of her chest), flies back when she runs, swings with her steps, and is never quite still.
     */
    public void swing(float phase, float walk, float age) {
        for (int n = 0; n < locks.length; ++n) {
            Lock l = locks[n];
            if (l.sway == 0) {
                continue;
            }
            for (int k = 0; k < l.segs.length; ++k) {
                float t = age * 0.07f + n * 1.3f - k * 0.8f;
                float pitch = ((k == 0 ? 0.45f : 0.2f) * walk + 0.035f * MathHelper.sin(t)) * l.sway;
                if (k == 0) {
                    pitch -= head.pitch * (l.z > 3 && head.pitch > 0 ? 0.5f : 0.9f);
                    if (l.z < 0) {
                        pitch = Math.min(pitch, 0.12f) - 0.1f * walk;
                    }
                }
                parts[n][k].pitch = l.segs[k].pitch + pitch;
                parts[n][k].roll = l.segs[k].roll
                        + (0.13f * walk * MathHelper.cos(phase - k * 0.8f + n) + 0.02f * MathHelper.sin(t * 0.83f)) * l.sway;
            }
        }
    }

}
