package cn.academy.block.tileentity;

import cn.academy.ACItems;
import cn.academy.block.ACTileEntities;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.item.ItemMeta;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.ITickable;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: getRenderBoundingBox (the multi block's bounds) is replaced by RenderBlockMulti#rendersOutsideBoundingBox.
 */
public class TileMatrix extends TileInventory implements IWirelessMatrix, IMultiTile, ITickable {

    // Client-only for display
    public int plateCount;

    int updateTicker;

    private String placerName = "";

    public TileMatrix(BlockPos pos, BlockState state) {
        super(ACTileEntities.MATRIX, pos, state, "wireless_matrix", 4);
    }

    @Override
    public boolean isValid(int slot, ItemStack stack) {
        if(stack.isEmpty())
            return false;
        if (0 <= slot && slot <= 2) {
            return stack.getItem() == ACItems.constraint_plate;
        } else if (slot == 3) {
            return stack.getItem() == ACItems.mat_core;
        } else {
            return false;
        }
    }

    //InfoBlockMulti delegation
    InfoBlockMulti info = new InfoBlockMulti(this);

    public void setPlacer(PlayerEntity player) {
        placerName = player.getName().getString();
    }

    public String getPlacerName() {
        return placerName;
    }

    @Override
    public void update() {
        info.update();

        if(info.getSubID() == 0) {
            if(!getWorld().isClient && ++updateTicker == 15) {
                updateTicker = 0;
                this.sync();
            }
        }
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

        placerName = nbt.getString("placer");
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);

        nbt.putString("placer", placerName);
    }

    @Override
    public int getMaxCountPerStack() {
        return 1;
    }

    //WEN
    /**
     * Server only.
     */
    public int getPlateCount() {
        int count = 0;
        for(int i = 0; i < 3; ++i) {
            if(!this.getStack(i).isEmpty())
                count++;
        }
        return count;
    }

    public int getCoreLevel() {
        ItemStack stack = getStack(3);
        return stack.isEmpty() ? 0 : ItemMeta.get(stack) + 1;
    }

    @Override
    public int getCapacity() {
        return isWorking() ? 8 * getCoreLevel() : 0;
    }

    @Override
    public double getBandwidth() {
        int L = getCoreLevel();
        return isWorking() ? L * L * 60 : 0;
    }

    @Override
    public double getRange() {
        return isWorking() ? 24 * Math.sqrt(getCoreLevel()) : 0;
    }

    private boolean isWorking() {
        return getCoreLevel() > 0 && getPlateCount() == 3;
    }

    private void sync() {
        NetworkMessage.sendToAllAround(
                TargetPoints.convert(this, 25),
                this, "sync", getPlateCount(), placerName);
    }

    @NetworkMessage.Listener(channel="sync", side=Side.CLIENT)
    private void hSync(int plateCount2, String placerName2) {
        plateCount = plateCount2;
        placerName = placerName2;
    }
}
