package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.datapart.CPData;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * Cat Engine tile entity.
 * Applies a CP bonus to nearby players when powered.
 * Radius: 8 blocks. CP bonus: +50 to maxCP.
 * TODO: requires energy input (connected to wireless network).
 */
public class TileCatEngine extends BlockEntity {

    private static final double RADIUS = 8.0;
    private static final float CP_BONUS = 50.0f;

    public TileCatEngine(BlockPos pos, BlockState state) {
        super(ACBlockEntities.CAT_ENGINE, pos, state);
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient || world.getTime() % 20 != 0) return;

        List<PlayerEntity> nearby = world.getEntitiesByClass(
                PlayerEntity.class,
                new net.minecraft.util.math.Box(pos).expand(RADIUS),
                p -> true);

        for (PlayerEntity player : nearby) {
            CPData cpData = CPData.get(player);
            cpData.addInterf("cat_engine_" + pos.toShortString(),
                    () -> world.getBlockEntity(pos) instanceof TileCatEngine);
            // TODO: actually give CP bonus (addMaxCP), not interference
        }
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
    }
}
