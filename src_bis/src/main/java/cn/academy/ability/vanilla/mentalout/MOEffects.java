package cn.academy.ability.vanilla.mentalout;

import cn.academy.ability.vanilla.mentalout.client.MOEffectsClient;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;

/**
 * The visual effects of Mental Out: sent by the server to the players around, drawn by MOEffectsClient (AcademyCraft
 * style particles and effect entities, no vanilla particles).
 */
public final class MOEffects {

    private MOEffects() {}

    public static final int GOLD = 0xFFFFC83C, PINK = 0xFFFF7EC0, RED = 0xFFFF5A50, GREY = 0xFFA8A8BC;

    private static final double RANGE = 48;

    private static final String CH_HIT = "hit", CH_PUFF = "puff", CH_HALO = "halo", CH_MARK = "mark",
            CH_AURA = "aura", CH_FIELD = "field";

    /** The signal of the remote reaches a mind. */
    public static void hit(Entity target, int color) {
        if (!target.getWorld().isClient) {
            float pitch = color == PINK ? 1.2f : color == RED ? 0.85f : 1.0f;
            target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(), MOSounds.SIGNAL,
                    SoundCategory.PLAYERS, 0.9f, pitch);
        }
        send(target, CH_HIT, target, color);
    }

    /** A mind that resisted or was released. */
    public static void puff(Entity target, int color) {
        send(target, CH_PUFF, target, color);
    }

    /** The halo of a frozen mind, for the given ticks. */
    public static void halo(Entity target, int ticks) {
        send(target, CH_HALO, target, ticks);
    }

    /** The periodic mark of a controlled mob. */
    public static void mark(Entity target) {
        send(target, CH_MARK, target);
    }

    /** Power rising around the body. */
    public static void aura(Entity target, int color) {
        send(target, CH_AURA, target, color);
    }

    /** The zone of a skill around the caster. */
    public static void field(Entity center, float radius, int color) {
        send(center, CH_FIELD, center, radius, color);
    }

    private static void send(Entity at, String channel, Object... args) {
        if (at.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(TargetPoints.convert(at, RANGE), NetworkMessage.staticCaller(MOEffects.class),
                channel, args);
    }

    // Client side: delegated to the client only class

    @Listener(channel = CH_HIT, side = Side.CLIENT)
    private static void c_hit(Entity target, int color) {
        MOEffectsClient.hit(target, color);
    }

    @Listener(channel = CH_PUFF, side = Side.CLIENT)
    private static void c_puff(Entity target, int color) {
        MOEffectsClient.puff(target, color);
    }

    @Listener(channel = CH_HALO, side = Side.CLIENT)
    private static void c_halo(Entity target, int ticks) {
        MOEffectsClient.halo(target, ticks, GOLD);
    }

    @Listener(channel = CH_MARK, side = Side.CLIENT)
    private static void c_mark(Entity target) {
        MOEffectsClient.mark(target, GOLD);
    }

    @Listener(channel = CH_AURA, side = Side.CLIENT)
    private static void c_aura(Entity target, int color) {
        MOEffectsClient.aura(target, color);
    }

    @Listener(channel = CH_FIELD, side = Side.CLIENT)
    private static void c_field(Entity center, float radius, int color) {
        MOEffectsClient.field(center, radius, color);
    }

}
