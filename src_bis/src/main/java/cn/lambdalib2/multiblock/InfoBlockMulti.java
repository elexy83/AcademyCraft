package cn.lambdalib2.multiblock;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Direction;

/**
 * Port of LambdaLib2 InfoBlockMulti: per-sub-block info of a multi block (direction and sub block id).
 */
public class InfoBlockMulti {

    final BlockEntity te;
    Direction dir = Direction.NORTH;
    int subID;

    private boolean loaded; // Client-Only flag. Indicate if it was synced.
    int syncCD; // Ticks until sending next sync request.

    InfoBlockMulti(BlockEntity _te, Direction _dir, int sid) {
        te = _te;
        dir = _dir;
        subID = sid;
    }

    public InfoBlockMulti(BlockEntity _te) {
        te = _te;
    }

    public InfoBlockMulti(BlockEntity _te, NbtCompound tag) {
        te = _te;
        load(tag);
    }

    public void update() {
        if (te.getWorld().isClient) {
            if (!loaded) {
                if (syncCD == 0) {
                    MsgBlockMulti.sendRequest(this);
                    syncCD = 10;
                } else {
                    --syncCD;
                }
            }
        } else {
            if (syncCD == 0) {
                syncCD = 20;
            }

            boolean fail = false;
            Block b = te.getCachedState().getBlock();
            if (!(b instanceof BlockMulti)) {
                fail = true;
            } else {
                BlockEntity ori = ((BlockMulti) b).getOriginTile(te);
                if (ori == null) {
                    fail = true;
                }
            }
            if (fail) { // Kill this block.
                te.getWorld().setBlockState(te.getPos(), Blocks.AIR.getDefaultState());
                te.getWorld().removeBlockEntity(te.getPos());
            }
        }
    }

    public boolean isLoaded() {
        return te.getWorld().isClient ? loaded : true;
    }

    public int getSubID() {
        return subID;
    }

    public Direction getDir() {
        return dir;
    }

    public void setLoaded() {
        loaded = true;
    }

    public void save(NbtCompound tag) {
        tag.putByte("dir", (byte) dir.ordinal());
        tag.putInt("sub", subID);
    }

    public void load(NbtCompound tag) {
        if (tag.contains("dir")) {
            dir = Direction.values()[tag.getByte("dir")];
            loaded = true;
        }
        if (tag.contains("sub")) {
            subID = tag.getInt("sub");
            loaded = true;
        }
    }

}
