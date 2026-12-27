package cn.academy.ability.vanilla.hydrohand;

import cn.academy.ability.vanilla.hydrohand.client.HydroEffectsClient;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoint;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * The visual effects of Hydro Hand (v3, POWER_DESIGN.md § 9): sent by the server to the players around, drawn by
 * HydroEffectsClient. What the currents do while the skills hold them (the armour, the vortex, the drill, the ball
 * forming) comes from HydroData; the messages tell the rest: the blows and when they hit, the ball thrown and where it
 * burst, the flight to a typhoon, a parried blow, the needles of the rain, the splashes of the server's own hits.
 */
public final class HydroEffects {

    private HydroEffects() {}

    private static final double RANGE = 64;

    private static final String CH_DISMISS = "dismiss", CH_COLLAPSE = "collapse", CH_STRIKE = "strike",
            CH_RUSH = "rush", CH_BURST = "burst", CH_BALL_BURST = "ball_burst", CH_TYPHOON = "typhoon",
            CH_RETURN = "return", CH_THROWN = "thrown", CH_PARRY = "parry", CH_VORTEX_HIT = "vortex_hit",
            CH_NEEDLE = "needle";

    /** The currents go back into the bucket. */
    public static void dismiss(PlayerEntity player) {
        send(player, CH_DISMISS, player);
    }

    /** The currents fall apart. */
    public static void collapse(PlayerEntity player) {
        HydroHelper.play(player, HydroSounds.SPLASH, 0.8f, 0.8f);
        send(player, CH_COLLAPSE, player);
    }

    /** Serpent Strike: a current strikes the target with blow kind (0..3: A from the side, B from above, C from the ground, D the whip), hitting in hitTicks. */
    public static void strike(PlayerEntity player, Entity target, int kind, int hitTicks) {
        send(player, CH_STRIKE, player, target, kind, hitTicks);
    }

    /** Hydra Rush: blows of the kinds ("ABCD"...), the first hitting in firstTicks, the others gapTicks apart. */
    public static void rush(PlayerEntity player, Entity target, String kinds, int firstTicks, int gapTicks) {
        send(player, CH_RUSH, player, target, kinds, firstTicks, gapTicks);
    }

    /** A hit of water (the chosen hit, 2D) at a point, along axis. */
    public static void burst(Entity in, Vec3d at, Vec3d axis, float scale, int swirls, int drops, float life) {
        send(in, at, CH_BURST, at, axis, scale, swirls, drops, life);
    }

    /** Hydro Sphere's ball bursting at a point, flying along axis: a big hit, drops, the ground wet under it. */
    public static void ballBurst(Entity in, Vec3d at, Vec3d axis) {
        send(in, at, CH_BALL_BURST, at, axis);
    }

    /** Typhoon: count currents fly to the spot (on the ground) and become its spout in ticks (they leave him). */
    public static void typhoon(PlayerEntity player, Vec3d spot, int count, int ticks, float radius) {
        send(player, CH_TYPHOON, player, spot, count, ticks, radius);
    }

    /** The ball burst at a point: count currents come back from it to the player. */
    public static void returnFrom(PlayerEntity player, Vec3d from, int count, int ticks) {
        send(player, CH_RETURN, player, from, count, ticks);
    }

    /** Hydro Sphere thrown: the currents in the ball fly with it. */
    public static void thrown(PlayerEntity player) {
        send(player, CH_THROWN, player);
    }

    /** Aqua Armor turned a blow away, coming along came. */
    public static void parry(PlayerEntity player, Vec3d came) {
        send(player, CH_PARRY, player, came);
    }

    /** Serpent Vortex hit something at a point. */
    public static void vortexHit(PlayerEntity player, Vec3d at) {
        send(player, CH_VORTEX_HIT, player, at);
    }

    /** Rain Barrage: a falling drop stops at from, turns to its target and flies into it at hit, along into. */
    public static void needle(Entity in, Vec3d from, Vec3d hit, Vec3d into) {
        send(in, hit, CH_NEEDLE, from, hit, into);
    }

    private static void send(Entity at, String channel, Object... args) {
        send(at, at.getPos(), channel, args);
    }

    private static void send(Entity in, Vec3d at, String channel, Object... args) {
        if (in.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(new TargetPoint(in.getWorld().getRegistryKey().getValue(), at.x, at.y, at.z, RANGE),
                NetworkMessage.staticCaller(HydroEffects.class), channel, args);
    }

    // Client side: delegated to the client only class

    @Listener(channel = CH_DISMISS, side = Side.CLIENT)
    private static void c_dismiss(PlayerEntity player) {
        HydroEffectsClient.dismiss(player);
    }

    @Listener(channel = CH_COLLAPSE, side = Side.CLIENT)
    private static void c_collapse(PlayerEntity player) {
        HydroEffectsClient.collapse(player);
    }

    @Listener(channel = CH_STRIKE, side = Side.CLIENT)
    private static void c_strike(PlayerEntity player, Entity target, int kind, int hitTicks) {
        HydroEffectsClient.strike(player, target, kind, hitTicks);
    }

    @Listener(channel = CH_RUSH, side = Side.CLIENT)
    private static void c_rush(PlayerEntity player, Entity target, String kinds, int firstTicks, int gapTicks) {
        HydroEffectsClient.rush(player, target, kinds, firstTicks, gapTicks);
    }

    @Listener(channel = CH_BURST, side = Side.CLIENT)
    private static void c_burst(Vec3d at, Vec3d axis, float scale, int swirls, int drops, float life) {
        HydroEffectsClient.burst(at, axis, scale, swirls, drops, life);
    }

    @Listener(channel = CH_BALL_BURST, side = Side.CLIENT)
    private static void c_ballBurst(Vec3d at, Vec3d axis) {
        HydroEffectsClient.ballBurst(at, axis);
    }

    @Listener(channel = CH_TYPHOON, side = Side.CLIENT)
    private static void c_typhoon(PlayerEntity player, Vec3d spot, int count, int ticks, float radius) {
        HydroEffectsClient.typhoon(player, spot, count, ticks, radius);
    }

    @Listener(channel = CH_RETURN, side = Side.CLIENT)
    private static void c_return(PlayerEntity player, Vec3d from, int count, int ticks) {
        HydroEffectsClient.returnFrom(player, from, count, ticks);
    }

    @Listener(channel = CH_THROWN, side = Side.CLIENT)
    private static void c_thrown(PlayerEntity player) {
        HydroEffectsClient.thrown(player);
    }

    @Listener(channel = CH_PARRY, side = Side.CLIENT)
    private static void c_parry(PlayerEntity player, Vec3d came) {
        HydroEffectsClient.parry(player, came);
    }

    @Listener(channel = CH_VORTEX_HIT, side = Side.CLIENT)
    private static void c_vortexHit(PlayerEntity player, Vec3d at) {
        HydroEffectsClient.vortexHit(player, at);
    }

    @Listener(channel = CH_NEEDLE, side = Side.CLIENT)
    private static void c_needle(Vec3d from, Vec3d hit, Vec3d into) {
        HydroEffectsClient.needle(from, hit, into);
    }

}
