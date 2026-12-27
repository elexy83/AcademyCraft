package cn.academy.robot;

import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoint;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;

/**
 * The visual effects of the security robots: sent by the server to the players around, shown by RobotEffectsClient.
 */
public final class RobotEffects {

    private RobotEffects() {}

    private static final double RANGE = 64;
    private static final String CH_NET = "net_wrap";

    /** A net wrapped around what a robot caught, for the given time. */
    public static void netWrap(Entity target, int ticks) {
        if (target.getWorld().isClient) {
            return;
        }
        NetworkMessage.sendToAllAround(new TargetPoint(target.getWorld().getRegistryKey().getValue(),
                        target.getX(), target.getY(), target.getZ(), RANGE),
                NetworkMessage.staticCaller(RobotEffects.class), CH_NET, target, ticks);
    }

    @Listener(channel = CH_NET, side = Side.CLIENT)
    private static void c_netWrap(Entity target, int ticks) {
        cn.academy.robot.client.RobotEffectsClient.netWrap(target, ticks);
    }

}
