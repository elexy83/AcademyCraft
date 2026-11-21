package cn.lambdalib2.multiblock;

import cn.lambdalib2.util.ITickable;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * Port of LambdaLib2 TileMulti: base block entity of multi blocks.
 */
public class TileMulti extends BlockEntity implements IMultiTile, ITickable {

    InfoBlockMulti info = new InfoBlockMulti(this);

    public TileMulti(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void update() {
        if (info != null)
            info.update();
    }

    @Override
    public InfoBlockMulti getBlockInfo() {
        return info;
    }

    @Override
    public void setBlockInfo(InfoBlockMulti i) {
        info = i;
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        info = new InfoBlockMulti(this, nbt);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);
    }

}
