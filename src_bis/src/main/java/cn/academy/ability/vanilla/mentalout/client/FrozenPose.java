package cn.academy.ability.vanilla.mentalout.client;

import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A frozen mind keeps its pose (client only; 2A of POWER_DESIGN.md § 11, « figé net »): its walk held in the middle of
 * its step (LimbAnimatorMixin) and its idle movements stopped (LivingEntityRendererMixin#getAnimationProgress), until
 * the freeze ends; the server stops its AI (MindControl.freeze). Its star stays lit as long, turning (MindStars.hold,
 * § 11.8).
 */
public final class FrozenPose {

    private FrozenPose() {}

    /** Held by LimbAnimatorMixin: the walk of a frozen entity. */
    public interface Limbs {
        /** Holds the walk where it is (true), or lets it go (false). */
        void ac$hold(boolean hold);
    }

    private static final class Hold {
        double until;
        float progress;
    }

    private static final Map<LivingEntity, Hold> held = new WeakHashMap<>();

    static void freeze(Entity e, int ticks) {
        if (!(e instanceof LivingEntity le)) {
            return;
        }
        if (ticks <= 0) {
            release(le);
            return;
        }
        Hold h = held.get(le);
        if (h == null) {
            h = new Hold();
            h.progress = le.age;
            ((Limbs) le.limbAnimator).ac$hold(true);
            held.put(le, h);
        }
        double now = GameTimer.getTime();
        h.until = now + ticks / 20.0;
        MindStars.hold(le, now, h.until);
    }

    private static void release(LivingEntity le) {
        if (held.remove(le) != null) {
            ((Limbs) le.limbAnimator).ac$hold(false);
            MindStars.unhold(le, GameTimer.getTime());
        }
    }

    /** The animation progress (LivingEntityRenderer#getAnimationProgress) of a frozen entity, or null. */
    public static Float animationProgress(LivingEntity e) {
        Hold h = held.isEmpty() ? null : held.get(e);
        return h == null ? null : h.progress;
    }

    static void tick() {
        if (held.isEmpty()) {
            return;
        }
        double now = GameTimer.getTime();
        for (LivingEntity e : new ArrayList<>(held.keySet())) {
            Hold h = held.get(e);
            if (h == null || e.isRemoved() || !e.isAlive() || now >= h.until) {
                release(e);
            }
        }
    }

    static void clear() {
        for (LivingEntity e : new ArrayList<>(held.keySet())) {
            release(e);
        }
        held.clear();
    }

}
