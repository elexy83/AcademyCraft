package cn.academy.energy.impl;

import cn.academy.AcademyCraft;
import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.block.IWirelessReceiver;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;

/**
 * Literal port of original AcademyCraft WirelessNet (balancing algorithm).
 */
public class WirelessNet {

    private static final double BUFFER_MAX = 2000;

    public final String ssid;
    private String password;
    private double buffer = 0;

    private final List<BlockPos> nodePositions = new ArrayList<>();
    private final Map<BlockPos, List<BlockPos>> generators = new HashMap<>();
    private final Map<BlockPos, List<BlockPos>> receivers = new HashMap<>();

    private BlockPos matrixPos;
    private World world;

    public WirelessNet(String ssid, String password) {
        this.ssid = ssid;
        this.password = password;
    }

    public void setWorld(World world) { this.world = world; }

    public boolean addNode(IWirelessNode node, String pwd) {
        if (!password.isEmpty() && !password.equals(pwd)) return false;
        BlockPos pos = node.getBlockPos2();
        if (!nodePositions.contains(pos)) {
            nodePositions.add(pos);
            generators.put(pos, new ArrayList<>());
            receivers.put(pos, new ArrayList<>());
        }
        return true;
    }

    public void removeNode(IWirelessNode node) {
        BlockPos pos = node.getBlockPos2();
        nodePositions.remove(pos);
        generators.remove(pos);
        receivers.remove(pos);
    }

    public void tick() {
        if (world == null) return;
        
        IWirelessMatrix matrix = getMatrix();
        if (matrix == null) return;

        // 1. Balance nodes (Original Algorithm)
        List<IWirelessNode> activeNodes = new ArrayList<>();
        double sum = 0, maxSum = 0;
        
        Collections.shuffle(nodePositions);
        for (BlockPos pos : new ArrayList<>(nodePositions)) {
            var be = world.getBlockEntity(pos);
            if (be instanceof IWirelessNode node) {
                activeNodes.add(node);
                sum += node.getEnergy();
                maxSum += node.getMaxEnergy();
            }
        }

        if (maxSum > 0) {
            double percent = sum / maxSum;
            double transferLeft = matrix.getBandwidth();
            
            for (IWirelessNode node : activeNodes) {
                double cur = node.getEnergy();
                double targ = node.getMaxEnergy() * percent;
                double delta = targ - cur;
                
                // Limit by node bandwidth and matrix bandwidth
                delta = Math.signum(delta) * Math.min(Math.abs(delta), Math.min(transferLeft, node.getBandwidth()));
                
                // Buffer constraint
                if (buffer + delta > BUFFER_MAX) delta = BUFFER_MAX - buffer;
                else if (buffer + delta < 0) delta = -buffer;
                
                transferLeft -= Math.abs(delta);
                buffer += delta;
                node.setEnergy(cur + delta);
                
                if (transferLeft <= 0) break;
            }
        }

        // 2. Local device transfers (Generators and Receivers)
        for (IWirelessNode node : activeNodes) {
            tickNodeLocal(node);
        }
    }

    private void tickNodeLocal(IWirelessNode node) {
        BlockPos nPos = node.getBlockPos2();
        
        // Generators -> Node
        List<BlockPos> gens = generators.getOrDefault(nPos, Collections.emptyList());
        for (BlockPos gPos : new ArrayList<>(gens)) {
            var be = world.getBlockEntity(gPos);
            if (be instanceof IWirelessGenerator gen) {
                double space = node.getMaxEnergy() - node.getEnergy();
                double amount = Math.min(gen.getBandwidth(), space);
                if (amount > 0) {
                    double pulled = gen.pullEnergy(amount);
                    node.setEnergy(node.getEnergy() + pulled);
                }
            }
        }

        // Node -> Receivers
        List<BlockPos> recs = receivers.getOrDefault(nPos, Collections.emptyList());
        for (BlockPos rPos : new ArrayList<>(recs)) {
            var be = world.getBlockEntity(rPos);
            if (be instanceof IWirelessReceiver rec) {
                double available = node.getEnergy();
                double needed = Math.min(rec.getMaxReceive() - rec.getCurrentEnergy(), node.getBandwidth());
                double transfer = Math.min(available, needed);
                if (transfer > 0) {
                    rec.receiveEnergy(transfer);
                    node.setEnergy(node.getEnergy() - transfer);
                }
            }
        }
    }

    private IWirelessMatrix getMatrix() {
        if (matrixPos == null) return null;
        var be = world.getBlockEntity(matrixPos);
        return be instanceof IWirelessMatrix m ? m : null;
    }

    public void setMatrixPos(BlockPos pos) { this.matrixPos = pos; }
    public String getPassword() { return password; }
    public double getBuffer() { return buffer; }
    public void setBuffer(double b) { this.buffer = b; }
    
    public List<BlockPos> getNodePositions() { return nodePositions; }
    public Map<BlockPos, List<BlockPos>> getGenerators() { return generators; }
    public Map<BlockPos, List<BlockPos>> getReceivers() { return receivers; }
}
