package cn.academy.ability.vanilla.teleporter.skill;

import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * object LTNetDelegate of LocationTeleport.scala.
 */
public enum LTNetDelegate {
    INSTANCE;

    public static final String MSG_ADD = "add";
    public static final String MSG_REMOVE = "remove";
    public static final String MSG_QUERY = "query";
    public static final String MSG_PERFORM = "perform";
    public static final String MSG_SOUND = "playsound";

    /** @StateEventCallback _init(FMLInitializationEvent) */
    public static void _init() {
        NetworkS11n.register(ArrayList.class);
        NetworkS11n.addDirectInstance(INSTANCE);
    }

    public static void send(String channel, Object... args) {
        NetworkMessage.sendToServer(INSTANCE, channel, args);
    }

    @Listener(channel=MSG_ADD, side={Side.SERVER})
    private void hAdd(PlayerEntity player, String name, Future<List<Location>> future) {
        LocTeleportData data = LocTeleportData.get(player);
        data.add(name, LocationTeleport.dimensionId(player.getWorld()),
            (float) player.getX(), (float) player.getY(), (float) player.getZ());
        future.sendResult(new ArrayList<>(data.locations()));
    }

    @Listener(channel=MSG_REMOVE, side={Side.SERVER})
    private void hRemove(PlayerEntity player, int id, Future<List<Location>> future) {
        LocTeleportData data = LocTeleportData.get(player);
        data.remove(id);
        future.sendResult(new ArrayList<>(data.locations()));
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    private void hPerform(PlayerEntity player, Location location) {
        LocationTeleport.INSTANCE.perform(player, location);
    }

}
