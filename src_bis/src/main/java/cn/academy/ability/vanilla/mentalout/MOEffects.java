package cn.academy.ability.vanilla.mentalout;

import cn.academy.ability.vanilla.mentalout.client.MOClient;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

/**
 * What Mental Out shows (line A of POWER_DESIGN.md § 11, ported § 11.7): only the target, like the anime. Sent by the
 * server to the players around, drawn by the client classes (MindStars, FrozenPose, ExteriorNegative):
 * <ul>
 * <li>the four-point star in the eyes of a mind: it lights at the signal (1.8 s), comes back a second every 4 s while
 * the mind is held, breaks when the mind resists, goes out when it is released; the shaded half takes the spell's tone
 * (pink for Affection Implant, red for Mind Scramble); Shokuhou's pale yellow star in the eyes of a player in Berserk
 * Mode, as long as it lasts;</li>
 * <li>the freeze: the frozen mind keeps its pose, its walk held in the middle of a step;</li>
 * <li>Exterior: everything inside its wave front turns into a low-contrast negative.</li>
 * </ul>
 * Nothing leaves the remote, nothing surrounds the target (no ring, halo, bubble or particle).
 */
public final class MOEffects {

    private MOEffects() {}

    /** The tones of the star: white (the anime), pink (Affection Implant), red (Mind Scramble), hers (Berserk). */
    public static final int WHITE = 0, PINK = 1, RED = 2, HER = 3;

    /** What the star does (MindStars). */
    public static final int STAR_LIGHT = 0, STAR_BACK = 1, STAR_BREAK = 2, STAR_OUT = 3;

    /** The star lit by the signal, then out (s). */
    public static final double LIGHT_HOLD = 1.8;
    /** While a mind is held, its star comes back for a second every this many ticks. */
    public static final int BACK_EVERY = 80;

    private static final double RANGE = 48;

    private static final String CH_STAR = "star", CH_FREEZE = "freeze", CH_EXTERIOR = "exterior", CH_BERSERK = "berserk";

    /** The signal of the remote reaches a mind: its sound, and the star in its eyes. */
    public static void signal(Entity target, int tone) {
        signalSound(target, tone);
        star(target, tone);
    }

    /** The sound of the signal reaching a mind (higher in pink, lower in red). */
    public static void signalSound(Entity target, int tone) {
        if (!target.getWorld().isClient) {
            float pitch = tone == PINK ? 1.2f : tone == RED ? 0.85f : 1.0f;
            target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(), MOSounds.SIGNAL,
                    SoundCategory.PLAYERS, 0.9f, pitch);
        }
    }

    /** The star lights in the eyes of a mind (1.8 s), without a sound (Exterior, Common Enemy). */
    public static void star(Entity target, int tone) {
        send(target, CH_STAR, target, STAR_LIGHT, tone);
    }

    /** A mind still held: its star comes back for a second. */
    public static void back(Entity target) {
        send(target, CH_STAR, target, STAR_BACK, WHITE);
    }

    /** The mind resisted: the star lights, then breaks into its four points. */
    public static void resist(Entity target, int tone) {
        send(target, CH_STAR, target, STAR_BREAK, tone);
    }

    /** The mind is released: its star goes out. */
    public static void release(Entity target) {
        send(target, CH_STAR, target, STAR_OUT, WHITE);
    }

    /** The mind is frozen for the given ticks (0: no longer): it keeps its pose. */
    public static void freeze(Entity target, int ticks) {
        send(target, CH_FREEZE, target, ticks);
    }

    /** Exterior, from the center: its wave front reaches the radius in exteriorGrowTicks, the negative behind it. */
    public static void exterior(Entity center, float radius) {
        send(center, Math.max(RANGE, radius + 16), CH_EXTERIOR, center.getPos(), radius);
    }

    /** The ticks the wave front of Exterior takes to reach the edge of the zone (0.6 s at 20 blocks, 1.7 s at 200). */
    public static int exteriorGrowTicks(double radius) {
        return (int) Math.max(12, Math.min(40, 10 + radius * 0.12));
    }

    /**
     * Berserk Mode: Shokuhou's star in the eyes of the player for the given ticks (0: the effects are gone); fresh when
     * it is cast (the star lights), not when it is only told again to the players around.
     */
    public static void berserk(Entity player, int ticks, boolean fresh) {
        send(player, CH_BERSERK, player, ticks, fresh);
    }

    private static void send(Entity at, String channel, Object... args) {
        send(at, RANGE, channel, args);
    }

    private static void send(Entity at, double range, String channel, Object... args) {
        if (at.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(TargetPoints.convert(at, range), NetworkMessage.staticCaller(MOEffects.class),
                channel, args);
    }

    // Client side: delegated to the client only class

    @Listener(channel = CH_STAR, side = Side.CLIENT)
    private static void c_star(Entity target, int kind, int tone) {
        MOClient.star(target, kind, tone);
    }

    @Listener(channel = CH_FREEZE, side = Side.CLIENT)
    private static void c_freeze(Entity target, int ticks) {
        MOClient.freeze(target, ticks);
    }

    @Listener(channel = CH_EXTERIOR, side = Side.CLIENT)
    private static void c_exterior(Vec3d center, float radius) {
        MOClient.exterior(center, radius);
    }

    @Listener(channel = CH_BERSERK, side = Side.CLIENT)
    private static void c_berserk(Entity player, int ticks, boolean fresh) {
        MOClient.berserk(player, ticks, fresh);
    }

}
