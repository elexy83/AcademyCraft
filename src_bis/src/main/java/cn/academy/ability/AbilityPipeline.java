package cn.academy.ability;

import cn.academy.event.BlockDestroyEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Port of the original AbilityPipeline.
 * Currently hardcodes properties to true. Later, can be hooked into a config system.
 */
public final class AbilityPipeline {

    private AbilityPipeline() {}

    /** @return Whether PvP is enabled. */
    public static boolean canAttackPlayer() {
        // TODO: Read from config
        return true;
    }

    /** @return Whether any block can be broken. */
    public static boolean canBreakBlock(World world) {
        // TODO: Read from config / dimension whitelist
        return true;
    }

    /**
     * Tests if the block at the specified coordinates can be broken by a certain player.
     * @return Whether the block can be really broken.
     */
    public static boolean canBreakBlock(World world, PlayerEntity player, BlockPos pos) {
        if (!canBreakBlock(world)) return false;
        BlockDestroyEvent event = new BlockDestroyEvent(world, player, pos);
        return !event.dispatch();
    }

    /**
     * Tests if the block at the specified coordinates can be broken.
     * @return Whether the block can be really broken.
     */
    public static boolean canBreakBlock(World world, BlockPos pos) {
        if (!canBreakBlock(world)) return false;
        BlockDestroyEvent event = new BlockDestroyEvent(world, pos);
        return !event.dispatch();
    }

    /**
     * Tests if the block at the specified coordinates can be broken by a certain player.
     * @return Whether the block can be really broken.
     */
    public static boolean canBreakBlock(PlayerEntity player, BlockPos pos) {
        return canBreakBlock(player.getWorld(), player, pos);
    }

    public static boolean canUseMouseWheel() {
        // TODO: Read from config
        return true;
    }
}
