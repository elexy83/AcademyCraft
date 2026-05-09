package cn.academy.block.tileentity;

import cn.academy.energy.api.block.IWirelessGenerator;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Base class for wireless energy generator tile entities.
 */
public abstract class TileGeneratorBase extends BlockEntity implements IWirelessGenerator {

    protected double bandwidth;
    private String nodePassword = "";

    protected TileGeneratorBase(BlockEntityType<?> type, double bandwidth, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.bandwidth = bandwidth;
    }

    /** @return Energy to inject this tick (server-side). */
    protected abstract double generatePerTick(World world, BlockPos pos);

    public void tick(World world, BlockPos pos, BlockState state) {
        if (world.isClient) return;
        double generated = generatePerTick(world, pos);
        if (generated > 0) {
            // Push energy into connected node
            cn.academy.energy.api.WirelessHelper.pushEnergy(this, generated);
        }
    }

    @Override public double getBandwidth()    { return bandwidth; }
    @Override public String getNodePassword() { return nodePassword; }
    public void setNodePassword(String p)     { this.nodePassword = p; }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putString("nodePassword", nodePassword);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        nodePassword = tag.getString("nodePassword");
    }

    @Nullable @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
