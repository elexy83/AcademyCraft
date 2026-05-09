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
 * Ability Interferer tile entity.
 * Applies interference to all ESPer players within range, preventing ability use.
 * Range: configurable, default 8 blocks.
 */
public class TileAbilityInterferer extends BlockEntity {

    private static final double RADIUS = 8.0;

    public TileAbilityInterferer(BlockPos pos, BlockState state) {
        super(ACBlockEntities.ABILITY_INTERFERER, pos, state);
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient || world.getTime() % 10 != 0) return;

        List<PlayerEntity> nearby = world.getEntitiesByClass(
                PlayerEntity.class,
                new net.minecraft.util.math.Box(pos).expand(RADIUS),
                p -> true);

        final BlockPos immutablePos = pos.toImmutable();
        for (PlayerEntity player : nearby) {
            CPData cpData = CPData.get(player);
            cpData.addInterf("ability_interferer_" + pos.toShortString(),
                    () -> {
                        BlockEntity be = world.getBlockEntity(immutablePos);
                        return be instanceof TileAbilityInterferer;
                    });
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
