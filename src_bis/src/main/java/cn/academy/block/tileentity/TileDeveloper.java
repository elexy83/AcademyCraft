package cn.academy.block.tileentity;

import cn.academy.ACBlockEntities;
import cn.academy.ability.develop.DeveloperType;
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
 * Ability Developer tile entity.
 * Handles skill learning / stimulation sessions for players.
 * TODO: implement session logic + GUI screen handler.
 */
public class TileDeveloper extends BlockEntity {

    public final DeveloperType developerType;
    private int stimulusLevel = 0;

    public TileDeveloper(DeveloperType type, BlockPos pos, BlockState state) {
        super(ACBlockEntities.DEVELOPER, pos, state);
        this.developerType = type;
    }

    public void tick(World world, BlockPos pos, BlockState state) { }

    public int getStimulusLevel() { return stimulusLevel; }
    public void setStimulusLevel(int v) { stimulusLevel = v; }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putInt("stimulusLevel", stimulusLevel);
        tag.putString("devType", developerType.name());
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        stimulusLevel = tag.getInt("stimulusLevel");
        // developerType is final from block; don't re-read
    }

    @Nullable @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) { return createNbt(registries); }
}
