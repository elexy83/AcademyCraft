package cn.academy.enemy.client;

import cn.academy.AcademyCraft;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The keyframed animations of a boss drawn on the player model (Sogiita Gunha, Kuroyoru Umidori), client only:
 * assets/academy/animations/&lt;name&gt;.json (the _doc of sogiita.json gives the conventions), previewed offline by
 * tools/sogiita/sogiita_anim.py with the same evaluation. A pose is N floats: the pitch, yaw and roll (radians) of the head
 * (added to where he looks), the body (lean, twist, roll), the arms (relative to the torso) and the legs, then how much the
 * hips drop (pixels).
 */
public final class PlayerAnimations {

    public static final int HEAD = 0, BODY = 3, RARM = 6, LARM = 9, RLEG = 12, LLEG = 15, DROP = 18, N = 19;
    private static final String[] PARTS = { "head", "body", "right_arm", "left_arm", "right_leg", "left_leg" };
    private static final float[] ZERO = new float[N];

    enum Ease { LINEAR, IN, OUT, INOUT, SNAP }

    /** A key: its time (ticks), how it is reached, its values (NaN: the base pose's). */
    record Key(float t, Ease ease, float[] v) {}

    public record Anim(float len, float recover, Key[] keys) {}

    /** No keyframe: from the pose he was in to the base one. */
    public static Anim back(float ticks) {
        return new Anim(ticks, ticks, new Key[0]);
    }

    private static final Set<String> NOT_BASES = Set.of("_doc", "run", "actions");

    private float runLeg = 62 * MathHelper.RADIANS_PER_DEGREE, runArm = 52 * MathHelper.RADIANS_PER_DEGREE,
            runBias = -14 * MathHelper.RADIANS_PER_DEGREE, runLean = 16 * MathHelper.RADIANS_PER_DEGREE;
    private final Map<String, float[]> bases = new HashMap<>();
    private final Map<String, Anim> actions = new HashMap<>();

    public PlayerAnimations(String name) {
        String path = "/assets/academy/animations/" + name + ".json";
        try (InputStream in = PlayerAnimations.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                if (!NOT_BASES.contains(e.getKey())) {
                    bases.put(e.getKey(), basePose(e.getValue().getAsJsonObject()));
                }
            }
            JsonObject run = o.getAsJsonObject("run");
            runLeg = run.get("leg").getAsFloat() * MathHelper.RADIANS_PER_DEGREE;
            runArm = run.get("arm").getAsFloat() * MathHelper.RADIANS_PER_DEGREE;
            runBias = run.get("arm_bias").getAsFloat() * MathHelper.RADIANS_PER_DEGREE;
            runLean = run.get("lean").getAsFloat() * MathHelper.RADIANS_PER_DEGREE;
            JsonObject acts = o.getAsJsonObject("actions");
            for (Map.Entry<String, JsonElement> e : acts.entrySet()) {
                JsonObject a = e.getValue().getAsJsonObject();
                if (!a.has("mirror")) {
                    actions.put(e.getKey(), anim(a));
                }
            }
            for (Map.Entry<String, JsonElement> e : acts.entrySet()) {
                JsonObject a = e.getValue().getAsJsonObject();
                if (a.has("mirror")) {
                    Anim src = actions.get(a.get("mirror").getAsString());
                    if (src != null) {
                        actions.put(e.getKey(), mirror(src));
                    }
                }
            }
        } catch (Exception ex) {
            AcademyCraft.log.error("The animations " + path + " could not be read", ex);
        }
    }

    @Nullable
    public Anim get(String name) {
        return actions.get(name);
    }

    /** A pose he keeps (the file's: "stance", "relaxed"...). */
    public float[] basePose(String name) {
        return bases.getOrDefault(name, ZERO);
    }

    private static float[] basePose(JsonObject o) {
        float[] v = pose(o);
        for (int i = 0; i < N; ++i) {
            v[i] = Float.isNaN(v[i]) ? 0 : v[i];
        }
        return v;
    }

    /** The values a JSON pose gives (NaN for the others). */
    private static float[] pose(JsonObject o) {
        float[] v = new float[N];
        Arrays.fill(v, Float.NaN);
        for (int p = 0; p < PARTS.length; ++p) {
            if (o.has(PARTS[p])) {
                JsonArray a = o.getAsJsonArray(PARTS[p]);
                for (int k = 0; k < 3; ++k) {
                    v[p * 3 + k] = a.get(k).getAsFloat() * MathHelper.RADIANS_PER_DEGREE;
                }
            }
        }
        if (o.has("drop")) {
            v[DROP] = o.get("drop").getAsFloat();
        }
        return v;
    }

    private static Anim anim(JsonObject a) {
        List<Key> keys = new ArrayList<>();
        for (JsonElement k : a.getAsJsonArray("keys")) {
            JsonObject ko = k.getAsJsonObject();
            Ease ease = ko.has("ease") ? Ease.valueOf(ko.get("ease").getAsString().toUpperCase()) : Ease.INOUT;
            keys.add(new Key(ko.get("t").getAsFloat(), ease, pose(ko)));
        }
        return new Anim(a.get("len").getAsFloat(), a.has("recover") ? a.get("recover").getAsFloat() : 0,
                keys.toArray(new Key[0]));
    }

    /** The same animation with the other side: the arms and legs swapped, the yaws and rolls reversed. */
    private static Anim mirror(Anim a) {
        Key[] keys = new Key[a.keys().length];
        for (int i = 0; i < keys.length; ++i) {
            float[] v = a.keys()[i].v(), m = new float[N];
            for (int p = 0; p < PARTS.length; ++p) {
                int src = p == 2 ? 3 : p == 3 ? 2 : p == 4 ? 5 : p == 5 ? 4 : p;
                m[p * 3] = v[src * 3];
                m[p * 3 + 1] = -v[src * 3 + 1];
                m[p * 3 + 2] = -v[src * 3 + 2];
            }
            m[DROP] = v[DROP];
            keys[i] = new Key(a.keys()[i].t(), a.keys()[i].ease(), m);
        }
        return new Anim(a.len(), a.recover(), keys);
    }

    static float ease(Ease e, float u) {
        u = MathHelper.clamp(u, 0, 1);
        return switch (e) {
            case LINEAR -> u;
            case IN -> u * u;
            case OUT -> 1 - (1 - u) * (1 - u);
            case SNAP -> 1 - (1 - u) * (1 - u) * (1 - u) * (1 - u);
            default -> u * u * (3 - 2 * u);
        };
    }

    /** The pose of an animation t ticks in, over the base pose, into out. */
    public static void eval(Anim a, float t, float[] base, float[] out) {
        eval(a, t, base, base, out);
    }

    /** The same, the animation leaving from another pose (the one he was in). */
    public static void eval(Anim a, float t, float[] base, float[] start, float[] out) {
        float[] prev = start;
        float tp = 0;
        for (Key k : a.keys()) {
            if (t <= k.t()) {
                float u = k.t() <= tp ? 1 : (t - tp) / (k.t() - tp);
                mix(prev, k.v(), base, ease(k.ease(), u), out);
                return;
            }
            prev = k.v();
            tp = k.t();
        }
        float u = a.recover() <= 0 ? 0 : (t - tp) / a.recover();
        mix(prev, base, base, ease(Ease.INOUT, u), out);
    }

    static void mix(float[] a, float[] b, float[] base, float u, float[] out) {
        for (int i = 0; i < N; ++i) {
            float x = Float.isNaN(a[i]) ? base[i] : a[i], y = Float.isNaN(b[i]) ? base[i] : b[i];
            out[i] = x + (y - x) * u;
        }
    }

    /**
     * The base pose: one of the file's (with a fighter's bounce or not), blended with the run cycle as he moves (run 0..1,
     * phase: the walk's).
     */
    public void base(float[] kind, boolean bounce, float age, float run, float phase, float[] out) {
        System.arraycopy(kind, 0, out, 0, N);
        if (bounce) {
            float bob = MathHelper.sin(age * 0.28f);
            out[DROP] += 0.6f + 0.6f * bob;
            float arms = 3 * MathHelper.RADIANS_PER_DEGREE * MathHelper.sin(age * 0.28f + 1);
            out[RARM] += arms;
            out[LARM] += arms;
        }
        if (run > 0) {
            float c = MathHelper.cos(phase), d = MathHelper.RADIANS_PER_DEGREE;
            float[] r = out.clone();
            r[RLEG] = c * runLeg;
            r[RLEG + 1] = 0;
            r[RLEG + 2] = 4 * d;
            r[LLEG] = -c * runLeg;
            r[LLEG + 1] = 0;
            r[LLEG + 2] = -4 * d;
            r[RARM] = -c * runArm + runBias;
            r[RARM + 1] = -10 * d;
            r[RARM + 2] = 8 * d;
            r[LARM] = c * runArm + runBias;
            r[LARM + 1] = 10 * d;
            r[LARM + 2] = -8 * d;
            r[BODY] = out[BODY] + runLean;
            r[BODY + 1] = out[BODY + 1] * 0.3f;
            r[BODY + 2] = 0;
            mix(out, r, out, run, out);
        }
    }

    /**
     * Puts the parts of the player model where a pose wants them: the torso bent at the hips, the shoulders following it, the
     * hips lowered as the legs spread (the feet stay on the ground); the outer layers with them.
     */
    public static void apply(PlayerEntityModel<?> m, float[] pose, float lookYaw, float lookPitch) {
        float lean = pose[BODY], twist = pose[BODY + 1];
        float vert = Math.max(MathHelper.cos(pose[RLEG]) * MathHelper.cos(pose[RLEG + 2]),
                MathHelper.cos(pose[LLEG]) * MathHelper.cos(pose[LLEG + 2]));
        float hip = 12 + Math.max(0, 12 - 12 * vert) + pose[DROP];
        float cl = MathHelper.cos(lean), sl = MathHelper.sin(lean), ct = MathHelper.cos(twist), st = MathHelper.sin(twist);
        float neckY = hip - 12 * cl, neckZ = -12 * sl;
        m.body.setPivot(0, neckY, neckZ);
        m.body.setAngles(lean, twist, pose[BODY + 2]);
        m.head.setPivot(0, neckY, neckZ);
        m.head.setAngles(lookPitch + pose[HEAD], lookYaw + pose[HEAD + 1], pose[HEAD + 2]);
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side < 0 ? m.rightArm : m.leftArm;
            int i = side < 0 ? RARM : LARM;
            float x = side * 5, y1 = 2 * cl, z1 = 2 * sl;
            arm.setPivot(x * ct + z1 * st, neckY + y1, neckZ - x * st + z1 * ct);
            arm.setAngles(pose[i] + lean, pose[i + 1] + twist, pose[i + 2]);
        }
        m.rightLeg.setPivot(-1.9f, hip, 0.1f);
        m.rightLeg.setAngles(pose[RLEG], pose[RLEG + 1], pose[RLEG + 2]);
        m.leftLeg.setPivot(1.9f, hip, 0.1f);
        m.leftLeg.setAngles(pose[LLEG], pose[LLEG + 1], pose[LLEG + 2]);
        m.hat.copyTransform(m.head);
        m.jacket.copyTransform(m.body);
        m.leftSleeve.copyTransform(m.leftArm);
        m.rightSleeve.copyTransform(m.rightArm);
        m.leftPants.copyTransform(m.leftLeg);
        m.rightPants.copyTransform(m.rightLeg);
    }

}
