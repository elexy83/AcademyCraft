package cn.academy.energy.api.block;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Marker interface for all block entities that participate in the wireless energy system.
 * Implementing classes must also be a {@link BlockEntity}.
 */
public interface IWirelessTile {
    default BlockEntity asBlockEntity() { return (BlockEntity) this; }
    default BlockPos getBlockPos2()     { return asBlockEntity().getPos(); }
    default World getWorld2()           { return asBlockEntity().getWorld(); }
}
