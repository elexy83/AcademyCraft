package cn.academy.ability.vanilla.darkmatter;

import cn.academy.ability.vanilla.darkmatter.client.DMEffectsClient;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoint;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * The visual effects of Dark Matter: sent by the server to the players around, drawn by DMEffectsClient (AcademyCraft
 * style effect entities, no vanilla particles). The wings themselves are drawn from DarkMatterData.
 */
public final class DMEffects {

    private DMEffects() {}

    /** Wing animations. */
    public static final int ACTION_FLAP = 0, ACTION_STRIKE = 1, ACTION_GALE = 2, ACTION_LANCE = 3, ACTION_DEPLOY = 4;

    private static final double RANGE = 64;

    private static final String CH_ACTION = "action", CH_GALE = "gale", CH_LANCE = "lance", CH_EXPLOSION = "explosion",
            CH_SPARKLE = "sparkle", CH_CONVERGE = "converge", CH_CUT = "cut", CH_LANCE_HIT = "lance_hit",
            CH_PRISM_HIT = "prism_hit";

    /** The wings of the player move (flap, sweep, lunge...). */
    public static void wingAction(PlayerEntity player, int action) {
        send(player, player.getPos(), CH_ACTION, player, action);
    }

    /** The glittering gust of Glittering Gale. */
    public static void gale(PlayerEntity player, float range) {
        send(player, player.getPos(), CH_GALE, player, range);
    }

    /** The bright line of a cut across an entity hit by Wing Strike (it moves with it). */
    public static void cut(PlayerEntity player, Entity target) {
        send(player, target.getPos(), CH_CUT, player, target);
    }

    /** Wing Lance goes through something at a point of its line. */
    public static void lanceHit(PlayerEntity player, Vec3d at) {
        send(player, at, CH_LANCE_HIT, player, at);
    }

    /** Sunlight Prism's light hits an entity. */
    public static void prismHit(PlayerEntity player, Entity target) {
        send(player, target.getPos(), CH_PRISM_HIT, player, target);
    }

    /** The wings of Wing Lance stretched to a point. */
    public static void lance(PlayerEntity player, Vec3d to) {
        send(player, player.getPos(), CH_LANCE, player, to);
    }

    /** The white explosion of Matter Sphere. */
    public static void explosion(Entity in, Vec3d at, float radius) {
        send(in, at, CH_EXPLOSION, at, radius);
    }

    /** A small burst of white sparkles. */
    public static void sparkle(Entity in, Vec3d at, float size) {
        send(in, at, CH_SPARKLE, at, size);
    }

    /** Matter gathering at a point (the creation of the beetle). */
    public static void converge(Entity in, Vec3d at) {
        send(in, at, CH_CONVERGE, at);
    }

    private static void send(Entity in, Vec3d at, String channel, Object... args) {
        if (in.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(new TargetPoint(in.getWorld().getRegistryKey().getValue(), at.x, at.y, at.z, RANGE),
                NetworkMessage.staticCaller(DMEffects.class), channel, args);
    }

    // Client side: delegated to the client only class

    @Listener(channel = CH_ACTION, side = Side.CLIENT)
    private static void c_action(PlayerEntity player, int action) {
        DMEffectsClient.wingAction(player, action);
    }

    @Listener(channel = CH_GALE, side = Side.CLIENT)
    private static void c_gale(PlayerEntity player, float range) {
        DMEffectsClient.gale(player, range);
    }

    @Listener(channel = CH_CUT, side = Side.CLIENT)
    private static void c_cut(PlayerEntity player, Entity target) {
        DMEffectsClient.cut(player, target);
    }

    @Listener(channel = CH_LANCE_HIT, side = Side.CLIENT)
    private static void c_lanceHit(PlayerEntity player, Vec3d at) {
        DMEffectsClient.lanceHit(player, at);
    }

    @Listener(channel = CH_PRISM_HIT, side = Side.CLIENT)
    private static void c_prismHit(PlayerEntity player, Entity target) {
        DMEffectsClient.prismHit(player, target);
    }

    @Listener(channel = CH_LANCE, side = Side.CLIENT)
    private static void c_lance(PlayerEntity player, Vec3d to) {
        DMEffectsClient.lance(player, to);
    }

    @Listener(channel = CH_EXPLOSION, side = Side.CLIENT)
    private static void c_explosion(Vec3d at, float radius) {
        DMEffectsClient.explosion(at, radius);
    }

    @Listener(channel = CH_SPARKLE, side = Side.CLIENT)
    private static void c_sparkle(Vec3d at, float size) {
        DMEffectsClient.sparkle(at, size);
    }

    @Listener(channel = CH_CONVERGE, side = Side.CLIENT)
    private static void c_converge(Vec3d at) {
        DMEffectsClient.converge(at);
    }

}
