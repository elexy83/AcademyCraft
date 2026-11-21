package cn.lambdalib2.util;

/**
 * 1.12's net.minecraft.util.ITickable for block entities: update() is called every tick on both sides.
 * Blocks hand out {@link #ticker()} as their BlockEntityTicker.
 */
public interface ITickable {

    void update();

    static <T extends net.minecraft.block.entity.BlockEntity> net.minecraft.block.entity.BlockEntityTicker<T> ticker() {
        return (world, pos, state, be) -> {
            if (be instanceof ITickable t) {
                t.update();
            }
        };
    }
}
