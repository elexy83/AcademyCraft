package cn.academy.energy.impl;

import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.block.IWirelessReceiver;

import java.util.*;

/**
 * Represents a single wireless energy network (SSID + password protected).
 * A network has one Matrix (owner), multiple Nodes, and per-Node connections
 * to Generators and Receivers.
 *
 * Port notes:
 * - Original used VBlocks (virtual block wrappers) for serialization.
 * - This version stores direct references and rebuilds on load from world data.
 * - Energy distribution is round-robin across nodes and receivers.
 */
public class WirelessNet {

    public final String ssid;
    private String password;

    private final List<IWirelessNode> nodes = new ArrayList<>();
    /** Per-node generators/receivers */
    private final Map<IWirelessNode, List<IWirelessGenerator>> generators = new HashMap<>();
    private final Map<IWirelessNode, List<IWirelessReceiver>>  receivers  = new HashMap<>();

    public WirelessNet(String ssid, String password) {
        this.ssid = ssid;
        this.password = password;
    }

    public boolean addNode(IWirelessNode node, String pwd) {
        if (!password.isEmpty() && !password.equals(pwd)) return false;
        if (!nodes.contains(node)) {
            nodes.add(node);
            generators.put(node, new ArrayList<>());
            receivers.put(node, new ArrayList<>());
        }
        return true;
    }

    public void removeNode(IWirelessNode node) {
        nodes.remove(node);
        generators.remove(node);
        receivers.remove(node);
    }

    public boolean containsNode(IWirelessNode node) {
        return nodes.contains(node);
    }

    public boolean addGenerator(IWirelessNode node, IWirelessGenerator gen) {
        List<IWirelessGenerator> list = generators.get(node);
        if (list == null || list.size() >= node.getCapacity()) return false;
        list.add(gen);
        return true;
    }

    public void removeGenerator(IWirelessNode node, IWirelessGenerator gen) {
        List<IWirelessGenerator> list = generators.get(node);
        if (list != null) list.remove(gen);
    }

    public boolean addReceiver(IWirelessNode node, IWirelessReceiver rec) {
        List<IWirelessReceiver> list = receivers.get(node);
        if (list == null || list.size() >= node.getCapacity()) return false;
        list.add(rec);
        return true;
    }

    public void removeReceiver(IWirelessNode node, IWirelessReceiver rec) {
        List<IWirelessReceiver> list = receivers.get(node);
        if (list != null) list.remove(rec);
    }

    /** Called each server tick by WirelessSystem. */
    public void tick() {
        for (IWirelessNode node : new ArrayList<>(nodes)) {
            tickNode(node);
        }
    }

    private void tickNode(IWirelessNode node) {
        // Generators push energy into the node
        List<IWirelessGenerator> gens = generators.getOrDefault(node, Collections.emptyList());
        for (IWirelessGenerator gen : new ArrayList<>(gens)) {
            double space = node.getMaxEnergy() - node.getEnergy();
            double amount = Math.min(gen.getBandwidth(), space);
            if (amount > 0) node.setEnergy(node.getEnergy() + amount);
        }

        // Receivers pull from the node
        List<IWirelessReceiver> recs = receivers.getOrDefault(node, Collections.emptyList());
        for (IWirelessReceiver rec : new ArrayList<>(recs)) {
            double available = node.getEnergy();
            double needed = Math.min(rec.getMaxReceive() - rec.getCurrentEnergy(), node.getBandwidth());
            double transfer = Math.min(available, needed);
            if (transfer > 0) {
                rec.receiveEnergy(transfer);
                node.setEnergy(node.getEnergy() - transfer);
            }
        }
    }

    public void dispose() {
        nodes.clear();
        generators.clear();
        receivers.clear();
    }

    public boolean resetPassword(String newPwd) {
        this.password = newPwd;
        return true;
    }

    public String getPassword() { return password; }
    public List<IWirelessNode> getNodes() { return Collections.unmodifiableList(nodes); }
}
