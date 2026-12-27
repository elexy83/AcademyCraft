package cn.academy.ability.vanilla.darkmatter.machine;

import cn.academy.block.tileentity.TileReceiverBase;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The matter fabricator of Dark Matter (not part of the original mod): a 3x3x3 multiblock receiving energy from the
 * wireless network. Full (250 000 IF), it lets a Dark Matter player of level 5 create his white beetle, which empties
 * it. Only the origin block (sub id 0) holds the data.
 */
public class TileMatterFabricator extends TileReceiverBase implements IMultiTile {

    public static final double CAPACITY = 250_000, BANDWIDTH = 400;
    private static final long NEVER = -1_000_000;

    private InfoBlockMulti info = new InfoBlockMulti(this);
    private int syncTicker;
    /** When the last beetle came out of it (the time of the world, ticks): RenderMatterFabricator opens its iris then. */
    private long released = NEVER;

    public TileMatterFabricator(BlockPos pos, BlockState state) {
        super(DarkMatterContent.MATTER_FABRICATOR_TILE, pos, state, "matter_fabricator", 0, CAPACITY, BANDWIDTH);
    }

    public boolean isOrigin() {
        return info != null && info.getSubID() == 0;
    }

    public boolean isCharged() {
        return energy >= CAPACITY - 1e-6;
    }

    /** The beetle was created: the reservoir is emptied, the iris of the machine opens to let it out. */
    public void drain() {
        energy = 0;
        World world = getWorld();
        if (world != null) {
            released = world.getTime();
        }
        markDirty();
        sync();
    }

    /** When the last beetle came out of it (the time of the world, ticks; far in the past if never). */
    public long released() {
        return released;
    }

    @Override
    public void update() {
        if (info != null) {
            info.update();
            if (info.getSubID() != 0) {
                return;
            }
        }
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        if (++syncTicker >= 20) {
            syncTicker = 0;
            sync();
        }
    }

    /** Sends the data to the players around (also done every second). */
    public void sync() {
        World world = getWorld();
        if (world != null && !world.isClient) {
            NetworkMessage.sendToAllAround(TargetPoints.convert(this, 48), this, ".tile.sync",
                    createNbt(world.getRegistryManager()));
        }
    }

    // Only the origin is a real receiver; the machine never gives energy back

    @Override
    public double getRequiredEnergy() {
        return isOrigin() ? super.getRequiredEnergy() : 0;
    }

    @Override
    public double injectEnergy(double amt) {
        return isOrigin() ? super.injectEnergy(amt) : amt;
    }

    @Override
    public double pullEnergy(double amt) {
        return 0;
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
        released = nbt.contains("released") ? nbt.getLong("released") : NEVER;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);
        nbt.putLong("released", released);
    }

}
