package cn.academy.enemy.sogiita;

import cn.academy.enemy.sogiita.client.SogiitaFx;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * What the server tells the players around about Sogiita Gunha's blows (SOGIITA_GUNHA.md, « Refonte », R.6): where each one
 * lands, which way its smoke goes, its colour. What only depends on what he is doing (the brush at his feet, the air his arm
 * cuts, his charge, his wall) needs no message: the client draws it as his action starts (EntitySogiita.clientHook).
 */
public final class SogiitaEffects {

    private SogiitaEffects() {}

    /** The colours of his smoke, one for each blow; the five of his second breath together only for that. */
    public static final int RED = 0, YELLOW = 1, GREEN = 2, BLUE = 3, PINK = 4, VIOLET = 5, COLORS = 6;

    /** His blows, as they land: at: where; dir: where the smoke goes. */
    public static final int PUNCH = 0, SWEEP = 1, CHOP = 2, UPPERCUT = 3, AIR_HOOK = 4, SLAM = 5, RUSH = 6, RING = 7, DIVE = 8;
    /** The one he slammed down lands; he takes off with a blast; he vanishes, he is back; he leaves, he is gone. */
    public static final int LANDS = 9, JUMP = 10, VANISH = 11, APPEAR = 12, LEAVE = 13, GONE = 14;
    /** He comes down from a jump. */
    public static final int TOUCH = 18;
    /** A small cloud (he points at him), one that covers him (he falls to one knee), five of them, one of each colour (he follows him). */
    public static final int POP = 15, FALL = 16, FIVE = 17;

    /** Seen from afar, like his explosions. */
    private static final double RANGE = 192;

    private static final String CH = "fx";

    static void send(EntitySogiita e, int what, int color, Vec3d at, Vec3d dir) {
        if (!e.getWorld().isClient) {
            NetworkMessage.sendToAllAround(TargetPoints.convert(e, RANGE), NetworkMessage.staticCaller(SogiitaEffects.class), CH, e, what, color, at, dir);
        }
    }

    @Listener(channel = CH, side = Side.CLIENT)
    private static void c_fx(Entity e, int what, int color, Vec3d at, Vec3d dir) {
        if (e instanceof EntitySogiita s) {
            SogiitaFx.strikes(s, what, color, at, dir);
        }
    }

}
