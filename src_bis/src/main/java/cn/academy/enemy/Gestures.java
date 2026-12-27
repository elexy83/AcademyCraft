package cn.academy.enemy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.List;

/**
 * The enemies share what they do by their tracked data, which the game only sends at the start of its next tick, whereas a
 * sound, a particle, a message or a thing thrown leaves in the tick it is made: without this, every gesture is seen a tick
 * after it is heard.
 */
public final class Gestures {

    private Gestures() {}

    /**
     * Tells the screens at once the data of a gesture that has just begun (the game sends the same again at its next tick).
     * Name every one of them, what the gesture is and its details: the list the tracker makes by itself
     * (getChangedEntries) leaves out those which are back at their first value, and the screens would keep the last gesture's.
     */
    public static void tell(Entity e, TrackedData<?>... data) {
        if (e.getWorld() instanceof ServerWorld w) {
            List<DataTracker.SerializedEntry<?>> l = new ArrayList<>(data.length);
            for (TrackedData<?> d : data) {
                l.add(entry(e, d));
            }
            w.getChunkManager().sendToNearbyPlayers(e, new EntityTrackerUpdateS2CPacket(e.getId(), l));
        }
    }

    private static <T> DataTracker.SerializedEntry<T> entry(Entity e, TrackedData<T> d) {
        return DataTracker.SerializedEntry.of(d, e.getDataTracker().get(d));
    }

}
