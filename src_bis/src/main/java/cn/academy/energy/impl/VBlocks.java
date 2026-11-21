package cn.academy.energy.impl;

import cn.academy.energy.api.block.*;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 */
public class VBlocks {
    
    static abstract class VBlock<T extends IWirelessTile> {
        
        protected final int x, y, z;
        protected final boolean ignoreChunk;
        
        public VBlock(BlockEntity te, boolean _ignoreChunk) {
            x = te.getPos().getX();
            y = te.getPos().getY();
            z = te.getPos().getZ();
            ignoreChunk = _ignoreChunk;
        }
        
        public VBlock(NbtCompound tag, boolean _ignoreChunk) {
            x = tag.getInt("x");
            y = tag.getInt("y");
            z = tag.getInt("z");
            ignoreChunk = _ignoreChunk;
        }
        
        public double distSq(VBlock another) {
            return MathUtils.distanceSq(another.x, another.y, another.z, x, y, z);
        }
        
        public boolean isLoaded(World world) {
//            return world.getChunkProvider().chunkExists(x >> 4, z >> 4);
            // 1.12 isChunkGeneratedAt: true when the chunk was loaded or saved (the tile entity access then loaded
            // it). The blocks of a network are always in generated chunks, so it is always true.
            return true;
        }
        
        public T get(World world) {
            if(!ignoreChunk && !isLoaded(world))
                return null;
            if(world == null)
                return null;

//            no need right now
//            world.getChunkProvider().loadChunk(x >> 4, z >> 4);
            
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            if(te == null || !isAcceptable(te)) {
                return null;
            }
            return (T) te;
        }
        
        public NbtCompound toNBT() {
            NbtCompound tag = new NbtCompound();
            tag.putInt("x", x);
            tag.putInt("y", y);
            tag.putInt("z", z);
            return tag;
        }
        
        @Override
        public int hashCode() {
            return x ^ y ^ z;
        }
        
        @Override
        public boolean equals(Object obj) {
            if(obj.getClass() != this.getClass()) {
                return false;
            }
            VBlock vb = (VBlock) obj;
            return vb.x == x && vb.y == y && vb.z == z;
        }
        
        @Override
        public String toString() {
            return getClass().getSimpleName() + "[" + x + ", " + y + ", " + z + "]";
        }
        
        protected abstract boolean isAcceptable(BlockEntity tile);
        
    }
    
    static class VWMatrix extends VBlock<IWirelessMatrix> {

        public VWMatrix(IWirelessMatrix te) {
            super((BlockEntity) te, true);
        }
        
        public VWMatrix(NbtCompound tag) {
            super(tag, true);
        }

        @Override
        protected boolean isAcceptable(BlockEntity tile) {
            return tile instanceof IWirelessMatrix;
        }
        
    }
    
    static class VWNode extends VBlock<IWirelessNode> {
        
        public VWNode(IWirelessNode te) {
            super((BlockEntity) te, false);
        }
        
        public VWNode(NbtCompound tag) {
            super(tag, false);
        }

        @Override
        protected boolean isAcceptable(BlockEntity tile) {
            return tile instanceof IWirelessNode;
        }
        
    }
    
    static class VNNode extends VBlock<IWirelessNode> {
        public VNNode(IWirelessNode te) {
            super((BlockEntity) te, true);
        }
        
        public VNNode(NbtCompound tag) {
            super(tag, true);
        }

        @Override
        protected boolean isAcceptable(BlockEntity tile) {
            return tile instanceof IWirelessNode;
        }
    }
    
    static class VNGenerator extends VBlock<IWirelessGenerator> {
        public VNGenerator(IWirelessGenerator te) {
            super((BlockEntity) te, true);
        }
        
        public VNGenerator(NbtCompound tag) {
            super(tag, true);
        }

        @Override
        protected boolean isAcceptable(BlockEntity tile) {
            return tile instanceof IWirelessGenerator;
        }
    }
    
    static class VNReceiver extends VBlock<IWirelessReceiver> {
        public VNReceiver(IWirelessReceiver te) {
            super((BlockEntity) te, true);
        }
        
        public VNReceiver(NbtCompound tag) {
            super(tag, true);
        }

        @Override
        protected boolean isAcceptable(BlockEntity tile) {
            return tile instanceof IWirelessReceiver;
        }
    }
    
}