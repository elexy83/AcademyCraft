package cn.academy.ability.vanilla.mentalout.vat;

import cn.academy.block.tileentity.TileReceiverBase;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.UUID;

/**
 * Exterior, the brain vat of Mental Out (not part of the original mod): a 5x5x8 multiblock receiving energy from the
 * wireless network. It first spends 20 IF/t for 30 minutes to grow its brain (paused without energy); once the brain
 * is developed, its 400 000 IF reservoir must be full for its owner (the player who placed it) to cast Exterior, which
 * empties it. Only the origin block (sub id 0) holds the data.
 */
public class TileExteriorVat extends TileReceiverBase implements IMultiTile, IRenderPass {

    public static final double CAPACITY = 400_000, BANDWIDTH = 200, DEVELOP_COST = 20;
    /** 30 minutes. */
    public static final int DEVELOP_TICKS = 36_000;

    private InfoBlockMulti info = new InfoBlockMulti(this);

    /** Brain development, 0 to 1. */
    public double development;
    public UUID owner;
    public String ownerName = "";
    private int syncTicker;

    public TileExteriorVat(BlockPos pos, BlockState state) {
        super(MentalOutContent.EXTERIOR_VAT_TILE, pos, state, "exterior_vat", 0, CAPACITY, BANDWIDTH);
    }

    public boolean isOrigin() {
        return info != null && info.getSubID() == 0;
    }

    public boolean isDeveloped() {
        return development >= 1;
    }

    public boolean isCharged() {
        return energy >= CAPACITY - 1e-6;
    }

    public boolean isReady() {
        return isDeveloped() && isCharged();
    }

    public void setOwner(PlayerEntity player) {
        owner = player.getUuid();
        ownerName = player.getName().getString();
        markDirty();
    }

    /** Exterior was cast: the reservoir is emptied. */
    public void drain() {
        energy = 0;
        markDirty();
        sync();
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
        if (development < 1 && energy >= DEVELOP_COST) {
            energy -= DEVELOP_COST;
            development = Math.min(1, development + 1.0 / DEVELOP_TICKS);
            markDirty();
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

    // Only the origin is a real receiver; the vat never gives energy back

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

    /** Rendered in pass 0 (metal, brain) and pass 1 (glass, liquid, bubbles: after the translucent terrain). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return true;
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
        development = nbt.getDouble("development");
        owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
        ownerName = nbt.getString("ownerName");
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        info.save(nbt);
        nbt.putDouble("development", development);
        if (owner != null) {
            nbt.putUuid("owner", owner);
        }
        nbt.putString("ownerName", ownerName);
    }

}
