package cn.academy.energy.impl;

import cn.academy.AcademyCraft;
import cn.academy.energy.api.block.*;
import cn.academy.energy.impl.VBlocks.*;
import cn.lambdalib2.util.IBlockSelector;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
//import net.minecraft.world.WorldSavedData;

import java.util.*;

/**
 * @author WeAthFolD
 *
 */
public class WiWorldData extends net.minecraft.world.PersistentState {
    
    public static final String ID = "AC_WEN_";
    
    /** 1.12: ID + dimension number. 1.21 dimensions are ids (':' and '/' can't be in a file name). */
    static String getID(World world) {
        return ID + world.getRegistryKey().getValue().toString().replace(':', '_').replace('/', '_');
    }

    private static net.minecraft.world.PersistentState.Type<WiWorldData> type() {
        return new net.minecraft.world.PersistentState.Type<>(() -> new WiWorldData("loaded"), (nbt, registries) -> {
            WiWorldData data = new WiWorldData("loaded");
            data.readFromNBT(nbt);
            return data;
        }, null);
    }
    
    //Set by get method, which should be the ONLY way to access WiWorldData
    World world;

    public WiWorldData(String fuckyoumojang) {
        super();
    }
    
    //-----WEN-----
    
    private IBlockSelector filterWirelessBlocks = new IBlockSelector() {

        @Override
        public boolean accepts(World world, int x, int y, int z, Block block) {
            BlockEntity te = world.getBlockEntity(new net.minecraft.util.math.BlockPos(x, y, z));
            return te instanceof IWirelessMatrix || te instanceof IWirelessNode;
        }
        
    };
    
    /***
     * Object valid for lookup: VWMatrix, VWNode
     */
    Map<Object, WirelessNet> netLookup = new HashMap<>();
    Set<WirelessNet> netList = new HashSet<>();
    
    /**
     * Internal, used to prevent concurrent modification.
     */
    private List<WirelessNet> toRemove = new ArrayList<>();
    
    private void tickNetwork() {
        for(WirelessNet net : toRemove) {
            this.doRemoveNetwork(net);
        }
        toRemove.clear();
        
        Iterator<WirelessNet> iter = netList.iterator();
        while (iter.hasNext()) {
            WirelessNet net = iter.next();
            if(net.isDisposed()) {
                toRemove.add(net);
            } else {
                net.world = world;
                net.tick();
            }
        }
    }
    
    boolean createNetwork(IWirelessMatrix matrix, String ssid, String password) {
        // Kill old net of the same matrix, if any
        VWMatrix vm = new VWMatrix(matrix);
        if(netLookup.containsKey(vm)) {
            WirelessNet old = netLookup.get(vm);
            doRemoveNetwork(old);
        }
        
        //Add new
        WirelessNet net = new WirelessNet(this, vm, ssid, password);
        doAddNetwork(net);
        
        return true;
    }

    private final List<BlockPos> _bufferBlockPos = new ArrayList<>();
    
    public Collection<WirelessNet> rangeSearch(int x, int y, int z, double range, int max) {
        WorldUtils.getBlocksWithin(_bufferBlockPos, world, x, y, z, range, max, filterWirelessBlocks);
        
        Set<WirelessNet> set = new HashSet<>();
        for(BlockPos bp : _bufferBlockPos) {
            BlockEntity te = world.getBlockEntity(bp);
            WirelessNet net;
            if(te instanceof IWirelessMatrix) {
                net = getNetwork((IWirelessMatrix) te);
            } else if(te instanceof IWirelessNode) {
                net = getNetwork((IWirelessNode) te);
            } else {
                throw new RuntimeException("Invalid BlockEntity");
            }
            if(net != null && net.isInRange(x, y, z) && net.getLoad() < net.getCapacity()) {
                set.add(net);
                if(set.size() >= max)
                    return set;
            }
        }

        return set;
    }
    
    public WirelessNet getNetwork(IWirelessMatrix matrix) {
        return privateGetNetwork(new VWMatrix(matrix));
    }
    
    public WirelessNet getNetwork(IWirelessNode node) {
        return privateGetNetwork(new VWNode(node));
    }

    private WirelessNet privateGetNetwork(Object key) {
        WirelessNet ret = netLookup.get(key);
        if (ret != null && ret.validate()) {
            return ret;
        } else {
            return null;
        }
    }
    
    private void doRemoveNetwork(WirelessNet net) {
        netList.remove(net);
        net.onCleanup(this);
    }
    
    private void doAddNetwork(WirelessNet net) {
        netList.add(net);
        net.onCreate(this);
    }
    
    private void loadNetwork(NbtCompound tag) {
        NbtList list = tag.getList("networks", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
        for(int i = 0; i < list.size(); ++i) {
            NbtCompound tag2 = list.getCompound(i);
            WirelessNet net = new WirelessNet(this, tag2);
            doAddNetwork(net);
        }
    }
    
    private void saveNetwork(NbtCompound tag) {
        NbtList list = new NbtList();
        for(WirelessNet net : netList) {
            if(!net.isDisposed()) {
                list.add(net.toNBT());
            }
        }
        tag.put("networks", list);
    }
    
    //-----NodeConn----
    Map<Object, NodeConn> nodeLookup = new HashMap<>();
    Set<NodeConn> nodeList = new HashSet<>();
    List<NodeConn> nToRemove = new ArrayList<>();
    
    /**
     * Get the node connection of a node. If not found will create a new one. Never returns null.
     */
    public NodeConn getNodeConnection(IWirelessNode node) {
        VNNode vnn = new VNNode(node);
        NodeConn ret = privateGetNodeConn(vnn);
        if(ret == null) {
            doAddNode(ret = new NodeConn(this, vnn));
        }
        return ret;
    }
    
    public NodeConn getNodeConnection(IWirelessUser user) {
        if(user instanceof IWirelessGenerator) {
            return privateGetNodeConn(new VNGenerator((IWirelessGenerator) user));
        } else if(user instanceof IWirelessReceiver) {
            return privateGetNodeConn(new VNReceiver((IWirelessReceiver) user));
        } else if (user == null) {
            return null;
        } else {
            throw new IllegalArgumentException("Invalid user type");
        }
    }

    private NodeConn privateGetNodeConn(Object key) {
        NodeConn ret = nodeLookup.get(key);
        if (ret != null && ret.validate()) {
            return ret;
        } else {
            return null;
        }
    }
    
    private void tickNode() {
        //if(true) return;
        
        for(NodeConn nc : nToRemove) {
            doRemoveNode(nc);
        }
        nToRemove.clear();
        
        Iterator<NodeConn> iter = nodeList.iterator();
        while(iter.hasNext()) {
            NodeConn conn = iter.next();
            if(conn.isDisposed()) {
                nToRemove.add(conn);
            } else {
                conn.tick();
            }
        }
    }
    
    private void doAddNode(NodeConn conn) {
        nodeList.add(conn);
        conn.onAdded(this);
    }
    
    private void doRemoveNode(NodeConn conn) {
        nodeList.remove(conn);
        conn.onCleanup(this);
    }
    
    private void loadNode(NbtCompound tag) {
        NbtList list = tag.getList("list", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
        debug("LoadNode " + list + (list.size()));
        for(int i = 0; i < list.size(); ++i) {
            doAddNode(new NodeConn(this, list.getCompound(i)));
        }
    }
    
    private void saveNode(NbtCompound tag) {
        NbtList list = new NbtList();
        for(NodeConn c : nodeList) {
            if(!c.isDisposed()) {
                list.add(c.toNBT());
            }
        }
        tag.put("list", list);
    }
    
    //-----Generic-----
    public void tick() {
        tickNetwork();
        tickNode();
    }
    
    public void readFromNBT(NbtCompound tag) {

        NbtCompound tag1 = tag.contains("net") ? tag.getCompound("net") : null;
        if(tag1 != null)
            loadNetwork(tag1);

        tag1 = tag.contains("node") ? tag.getCompound("node") : null;
        if(tag1 != null)
            loadNode(tag1);
    }

    @Override
    public NbtCompound writeNbt(NbtCompound tag, net.minecraft.registry.RegistryWrapper.WrapperLookup registries) {
        NbtCompound tag1 = new NbtCompound();
        saveNetwork(tag1);
        tag.put("net", tag1);
        
        tag1 = new NbtCompound();
        saveNode(tag1);
        tag.put("node", tag1);
        return tag;
    }
    
    public static WiWorldData get(World world) {
        if(world.isClient) {
            throw new RuntimeException("Not allowed to create WiWorldData in client");
        }
//        MapStorage storage = IS_GLOBAL ? world.getMapStorage() : world.getPerWorldStorage();
        // getPerWorldStorage: the per dimension storage of 1.21
        net.minecraft.world.PersistentStateManager storage =
                ((net.minecraft.server.world.ServerWorld) world).getPersistentStateManager();
        String id = getID(world);
        WiWorldData ret = storage.getOrCreate(type(), id);
        ret.world = world;
        return ret;
    }
    
    public static WiWorldData getNonCreate(World world) {
        net.minecraft.world.PersistentStateManager storage =
                ((net.minecraft.server.world.ServerWorld) world).getPersistentStateManager();
        WiWorldData data = storage.get(type(), getID(world));
        if(data != null) data.world = world;
        return data;
    }
    
    @Override
    public boolean isDirty() {
        return true;
    }
    
    private void debug(Object msg) {
        AcademyCraft.log.info("WiWorldData: " + msg);
    }

}