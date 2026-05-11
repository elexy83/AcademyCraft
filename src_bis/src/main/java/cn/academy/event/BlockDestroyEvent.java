package cn.academy.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Fired to test if a block can be destroyed by a skill.
 * If canceled (isCanceled() == true), the block should not be destroyed.
 */
public class BlockDestroyEvent {

    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onBlockDestroy(event); });

    public interface Callback {
        void onBlockDestroy(BlockDestroyEvent event);
    }

    public final World world;
    public final PlayerEntity player; // Can be null
    public final BlockPos pos;

    private boolean canceled = false;

    public BlockDestroyEvent(World world, PlayerEntity player, BlockPos pos) {
        this.world = world;
        this.player = player;
        this.pos = pos;
    }

    public BlockDestroyEvent(World world, BlockPos pos) {
        this(world, null, pos);
    }

    public BlockDestroyEvent(PlayerEntity player, BlockPos pos) {
        this(player.getWorld(), player, pos);
    }

    public boolean isCanceled() {
        return canceled;
    }

    public void setCanceled(boolean canceled) {
        this.canceled = canceled;
    }

    /**
     * Dispatches the event to all listeners and returns whether it was canceled.
     * @return true if canceled, false otherwise
     */
    public boolean dispatch() {
        EVENT.invoker().onBlockDestroy(this);
        return isCanceled();
    }
}
