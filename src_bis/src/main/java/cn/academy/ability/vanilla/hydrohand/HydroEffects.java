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
 * The visual effects of Hydro Hand: sent by the server to the players around, drawn by HydroEffectsClient (AcademyCraft
 * style effect entities, no vanilla particles). The serpents themselves are drawn from HydroData.
 */
public final class HydroEffects {

    private HydroEffects() {}

    private static final double RANGE = 64;

    private static final String CH_SUMMON = "summon", CH_DISMISS = "dismiss", CH_COLLAPSE = "collapse",
            CH_STRIKE = "strike", CH_SPLASH = "splash", CH_TO_POINT = "to_point", CH_RETURN = "return",
            CH_DROP = "drop";

    /** Water rises from the bucket and becomes the serpents. */
    public static void summon(PlayerEntity player) {
        send(player, CH_SUMMON, player);
    }

    /** The serpents go back into the bucket. */
    public static void dismiss(PlayerEntity player) {
        send(player, CH_DISMISS, player);
    }

    /** The serpents fall apart. */
    public static void collapse(PlayerEntity player) {
        HydroHelper.play(player, HydroSounds.SPLASH, 0.8f, 0.8f);
        send(player, CH_COLLAPSE, player);
    }

    /** A serpent darts from the player to the target in outTicks (after delay ticks) and comes back. */
    public static void strike(PlayerEntity player, Entity target, int outTicks, int delay) {
        send(player, CH_STRIKE, player, target, outTicks, delay);
    }

    /** A splash of water. */
    public static void splash(Entity in, Vec3d at, float radius) {
        send(in, at, CH_SPLASH, at, radius);
    }

    /** Serpents fly from the player to a point (they leave him). */
    public static void toPoint(PlayerEntity player, Vec3d to, int count, int ticks) {
        send(player, CH_TO_POINT, player, to, count, ticks);
    }

    /** Serpents fly back from a point to the player. */
    public static void returnFrom(PlayerEntity player, Vec3d from, int count, int ticks) {
        send(player, CH_RETURN, player, from, count, ticks);
    }

    /** A rain drop pulled from the sky to a point. */
    public static void drop(Entity in, Vec3d from, Vec3d to, int ticks) {
        send(in, to, CH_DROP, from, to, ticks);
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

    @Listener(channel = CH_SUMMON, side = Side.CLIENT)
    private static void c_summon(PlayerEntity player) {
        HydroEffectsClient.summon(player);
    }

    @Listener(channel = CH_DISMISS, side = Side.CLIENT)
    private static void c_dismiss(PlayerEntity player) {
        HydroEffectsClient.dismiss(player);
    }

    @Listener(channel = CH_COLLAPSE, side = Side.CLIENT)
    private static void c_collapse(PlayerEntity player) {
        HydroEffectsClient.collapse(player);
    }

    @Listener(channel = CH_STRIKE, side = Side.CLIENT)
    private static void c_strike(PlayerEntity player, Entity target, int outTicks, int delay) {
        HydroEffectsClient.strike(player, target, outTicks, delay);
    }

    @Listener(channel = CH_SPLASH, side = Side.CLIENT)
    private static void c_splash(Vec3d at, float radius) {
        HydroEffectsClient.splash(at, radius);
    }

    @Listener(channel = CH_TO_POINT, side = Side.CLIENT)
    private static void c_toPoint(PlayerEntity player, Vec3d to, int count, int ticks) {
        HydroEffectsClient.travel(player, to, count, ticks, false);
    }

    @Listener(channel = CH_RETURN, side = Side.CLIENT)
    private static void c_return(PlayerEntity player, Vec3d from, int count, int ticks) {
        HydroEffectsClient.travel(player, from, count, ticks, true);
    }

    @Listener(channel = CH_DROP, side = Side.CLIENT)
    private static void c_drop(Vec3d from, Vec3d to, int ticks) {
        HydroEffectsClient.drop(from, to, ticks);
    }

}
