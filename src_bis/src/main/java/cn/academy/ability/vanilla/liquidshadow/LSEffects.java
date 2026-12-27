package cn.academy.ability.vanilla.liquidshadow;

import cn.academy.ability.vanilla.liquidshadow.client.LSEffectsClient;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoint;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * The visual effects of Liquid Shadow: sent by the server to the players around, drawn by LSEffectsClient (liquid metal
 * in the style of AcademyCraft, no vanilla particles).
 */
public final class LSEffects {

    private LSEffects() {}

    private static final double RANGE = 64;

    private static final String CH_SPLASH = "splash", CH_TRAVEL = "travel", CH_CLONE = "clone", CH_SLAM = "slam",
            CH_STREAK = "streak", CH_MELT = "melt", CH_SWING = "swing", CH_CLONE_SLAM = "clone_slam", CH_BURST = "burst";

    /** A splash of liquid metal. */
    public static void splash(Entity in, Vec3d at, float size) {
        send(in, at, CH_SPLASH, at, size);
    }

    /** Liquid flying from a point to an entity (the recovery of a thrown weapon). */
    public static void travel(Entity in, Vec3d from, Entity to) {
        send(in, from, CH_TRAVEL, from, to);
    }

    /** A clone starting an attack on its target (CloneMoves: its kind), facing yaw meanwhile. */
    public static void cloneAttack(Entity clone, Entity target, int kind, float yaw) {
        send(clone, clone.getPos(), CH_CLONE, clone, target, kind, yaw);
    }

    /** The hammer of a clone smashing the ground at a point. */
    public static void cloneSlam(Entity clone, Vec3d at, float radius) {
        send(clone, at, CH_CLONE_SLAM, at, radius);
    }

    /** White streaks bursting out of a blow (the clone's clips): count of them from rIn to rOut, width wide. */
    public static void burst(Entity in, Vec3d at, int count, float rIn, float rOut, float width) {
        send(in, at, CH_BURST, at, count, rIn, rOut, width);
    }

    /** The hammer of Liquid Hammer swung down (it strikes LiquidHammer.SWING ticks later, see slam). */
    public static void swing(PlayerEntity player) {
        send(player, player.getPos(), CH_SWING, player);
    }

    /** The hammer of Liquid Hammer smashing the ground at a point, and its wave. */
    public static void slam(PlayerEntity player, Vec3d at, float radius) {
        send(player, at, CH_SLAM, player, at, radius);
    }

    /** A streak of liquid from a point to another, splashing at its end (to the sky, a falling spike). */
    public static void streak(Entity in, Vec3d from, Vec3d to, int ticks) {
        send(in, to, CH_STREAK, from, to, ticks);
    }

    /** A clone melting into a puddle (its death). */
    public static void melt(Entity clone, Vec3d at) {
        send(clone, at, CH_MELT, at);
    }

    private static void send(Entity in, Vec3d at, String channel, Object... args) {
        if (in.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(new TargetPoint(in.getWorld().getRegistryKey().getValue(), at.x, at.y, at.z, RANGE),
                NetworkMessage.staticCaller(LSEffects.class), channel, args);
    }

    // Client side: delegated to the client only class

    @Listener(channel = CH_SPLASH, side = Side.CLIENT)
    private static void c_splash(Vec3d at, float size) {
        LSEffectsClient.splash(at, size);
    }

    @Listener(channel = CH_TRAVEL, side = Side.CLIENT)
    private static void c_travel(Vec3d from, Entity to) {
        LSEffectsClient.travel(from, to);
    }

    @Listener(channel = CH_CLONE, side = Side.CLIENT)
    private static void c_clone(Entity clone, Entity target, int kind, float yaw) {
        LSEffectsClient.cloneAttack(clone, target, kind, yaw);
    }

    @Listener(channel = CH_BURST, side = Side.CLIENT)
    private static void c_burst(Vec3d at, int count, float rIn, float rOut, float width) {
        LSEffectsClient.burst(at, count, rIn, rOut, width);
    }

    @Listener(channel = CH_CLONE_SLAM, side = Side.CLIENT)
    private static void c_cloneSlam(Vec3d at, float radius) {
        LSEffectsClient.cloneSlam(at, radius);
    }

    @Listener(channel = CH_SLAM, side = Side.CLIENT)
    private static void c_slam(PlayerEntity player, Vec3d at, float radius) {
        LSEffectsClient.slam(player, at, radius);
    }

    @Listener(channel = CH_SWING, side = Side.CLIENT)
    private static void c_swing(PlayerEntity player) {
        LSEffectsClient.swing(player);
    }

    @Listener(channel = CH_STREAK, side = Side.CLIENT)
    private static void c_streak(Vec3d from, Vec3d to, int ticks) {
        LSEffectsClient.streak(from, to, ticks);
    }

    @Listener(channel = CH_MELT, side = Side.CLIENT)
    private static void c_melt(Vec3d at) {
        LSEffectsClient.melt(at);
    }

}
