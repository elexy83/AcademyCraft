package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.energy.api.block.IWirelessMatrix;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Energy Matrix tile entity — manages a wireless energy network.
 * Literal port.
 */
public class TileMatrix extends BlockEntity implements IWirelessMatrix {

    private String ssid = "AcademyCraft Network";
    private String password = "";

    public TileMatrix(BlockPos pos, BlockState state) {
        super(ACBlockEntities.MATRIX, pos, state);
    }

    public void tick(World world, BlockPos pos, BlockState state) {
        // Energy network ticking handled by WirelessSystem
    }

    @Override public String getSsid()         { return ssid; }
    @Override public double getBandwidth()    { return 500; }
    @Override public int    getCapacity()     { return 10; }
    @Override public double getRange()        { return 20; }
    @Override public String getNodePassword() { return password; }

    public void setSsid(String s)         { this.ssid = s; }
    public void setPassword(String p)     { this.password = p; }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putString("ssid", ssid);
        tag.putString("password", password);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        ssid = tag.getString("ssid");
        password = tag.getString("password");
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
