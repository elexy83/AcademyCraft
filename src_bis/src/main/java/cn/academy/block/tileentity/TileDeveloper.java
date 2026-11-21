package cn.academy.block.tileentity;

import cn.academy.ability.client.ui.DeveloperUI;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.block.ACTileEntities;
import cn.academy.block.block.BlockDeveloper;
import cn.lambdalib2.multiblock.IMultiTile;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.Side;
import com.google.common.base.Preconditions;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: getRenderBoundingBox (the multi block's bounds) is replaced by RenderBlockMulti#rendersOutsideBoundingBox.
 */
public abstract class TileDeveloper extends TileReceiverBase implements IMultiTile, IDeveloper {

    private static final String
        MSG_OPEN_GUI = "gui",
        MSG_UNUSE = "unuse",
        MSG_SYNC  = "sync";

    public static class Normal extends TileDeveloper {
        public Normal(BlockPos pos, BlockState state) {
            super(ACTileEntities.DEVELOPER_NORMAL, pos, state, DeveloperType.NORMAL);
        }
    }

    public static class Advanced extends TileDeveloper {
        public Advanced(BlockPos pos, BlockState state) {
            super(ACTileEntities.DEVELOPER_ADVANCED, pos, state, DeveloperType.ADVANCED);
        }
    }

    public final DeveloperType type;

    private int syncCD;

    private PlayerEntity user;

    private TileDeveloper(BlockEntityType<?> beType, BlockPos pos, BlockState state, DeveloperType _type) {
        super(beType, pos, state, "ability_developer", 2, _type.getEnergy(), _type.getBandwidth());
        type = _type;
    }

    @Override
    public void update() {
        if(info != null) {
            info.update();
            if(info.getSubID() != 0)
                return;

            super.update();

            if(++syncCD == 20) {
                syncCD = 0;
                send(MSG_SYNC, user);
            }
        }
    }

    public PlayerEntity getUser() {
        return user;
    }

    /**
     * SERVER only. Start let the player use the developer, if currently no user is using it.
     */
    public boolean use(PlayerEntity player) {
        Preconditions.checkState(!player.getWorld().isClient);

        if(info.getSubID() != 0) {
            TileDeveloper te = getOrigin();
            return te == null ? false : te.use(player);
        }

        if (user != null) {
            unuse();
        }

        user = player;
        send(MSG_OPEN_GUI, player);
        return true;
    }

    private TileDeveloper getOrigin() {
        BlockDeveloper dev = (BlockDeveloper) getCachedState().getBlock();
        BlockEntity te = dev.getOriginTile(this);

        return te instanceof TileDeveloper ? (TileDeveloper) te : null;
    }

    /**
     * Is effective in BOTH CLIENT AND SERVER. Let the current player(if is equal to argument) go away from the developer.
     */
    public void unuse(PlayerEntity p) {
        if(info.getSubID() != 0) {
            TileDeveloper te = getOrigin();
            if(te != null) {
                te.unuse(p);
            }
        } else {
            if(getWorld().isClient) {
                send(MSG_UNUSE, p);
            } else {
                if(user != null && user.equals(p))
                    unuse();
            }
        }
    }

    private void unuse() {
        user = null;
    }

    @Override
    public boolean tryPullEnergy(double amount) {
        if(energy < amount)
            return false;
        pullEnergy(amount);
        return true;
    }

    @Override
    public void onGuiClosed() {
        send(MSG_UNUSE, user);
    }

    private void send(String channel, Object ...args) {
        if (getWorld().isClient) {
            NetworkMessage.sendToServer(this, channel, args);
        } else {
            NetworkMessage.sendToAllAround(TargetPoints.convert(this, 10), this, channel, args);
        }
    }

    public final DeveloperType getDeveloperType() {
        return type;
    }

    @Listener(channel=MSG_OPEN_GUI, side=Side.CLIENT)
    private void hOpenGui(PlayerEntity player) {
        // Sync the player right away to prevent bad lookup
        this.user = player;

        if (MinecraftClient.getInstance().player.equals(player)) {
            DeveloperUI.display(this);
        }
    }

    @Listener(channel=MSG_UNUSE, side=Side.SERVER)
    private void hUnuse(PlayerEntity player) {
        unuse(player);
    }

    @Listener(channel=MSG_SYNC, side=Side.CLIENT)
    private void hSync(PlayerEntity player) {
        this.user = player;
    }

    private InfoBlockMulti info = new InfoBlockMulti(this);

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
