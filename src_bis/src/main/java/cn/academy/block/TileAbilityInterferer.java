package cn.academy.block;

import cn.academy.block.block.BlockAbilityInterferer;
import cn.academy.block.tileentity.TileReceiverBase;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CPData.IInterfSource;
import cn.academy.energy.IFConstants;
import cn.academy.support.EnergyItemHelper;
import cn.lambdalib2.s11n.nbt.NBTS11n;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.TickScheduler;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import static cn.academy.block.AbilityInterf.*;

/**
 * class TileAbilityInterferer of AbilityInterferer.scala.
 * <p>
 * The whitelist was immutable (scala SortedSet): {@link #whitelist()} is read-only, the setters replace it.
 */
public class TileAbilityInterferer extends TileReceiverBase implements SidedInventory {

    final TickScheduler scheduler = new TickScheduler();

    private String sourceName_;

    /** lazy val sourceName ("interferer@" + dimension + " " + pos) */
    String sourceName() {
        if (sourceName_ == null) {
            sourceName_ = "interferer@" + getWorld().getRegistryKey().getValue() + " " + pos;
        }
        return sourceName_;
    }

    Box testBB() {
        return WorldUtils.minimumBounds(
            new Vec3d(pos.getX() + 0.5 - range_, pos.getY() + 0.5 - range_, pos.getZ() + 0.5 - range_),
            new Vec3d(pos.getX() + 0.5 + range_, pos.getY() + 0.5 + range_, pos.getZ() + 0.5 + range_));
    }

    private boolean enabled_ = false;
    private String placer_ = null;  // Option[String]
    private SortedSet<String> whitelist_ = Collections.unmodifiableSortedSet(new TreeSet<>());
    private double range_ = minRange;

    public TileAbilityInterferer(BlockPos pos, BlockState state) {
        super(ACTileEntities.ABILITY_INTERFERER, pos, state, "ability_interferer", 1, 10000, IFConstants.LATENCY_MK1);

        // Check player in the area and interfere them
        scheduler.every(10).atOnly(Side.SERVER).condition(() -> enabled_).run(() -> {
            if (cost()) {
                Box boundingBox = testBB();
                List<Entity> players = WorldUtils.getEntities(getWorld(), boundingBox, EntitySelectors.survivalPlayer());
                for (Entity e : players) {
                    if (e instanceof PlayerEntity) {
                        PlayerEntity player = (PlayerEntity) e;
                        CPData.get(player).addInterf(sourceName(), new IInterfSource() {
                            @Override
                            public boolean interfering() {
                                return boundingBox.contains(new Vec3d(player.getX(), player.getY(), player.getZ())) &&
                                    !TileAbilityInterferer.this.isRemoved() &&
                                    !player.getAbilities().creativeMode &&
                                    enabled_;
                            }
                        });
                    } else {
                        throw new IllegalStateException("MatchError: " + e);
                    }
                }
            }
            else
                enabled_ = false;
        });

        // Sync data to client
        scheduler.every(20).atOnly(Side.SERVER).run(this::sync);
    }

    public boolean enabled() {
        return enabled_;
    }

    public double range() {
        return range_;
    }

    public SortedSet<String> whitelist() {
        return whitelist_;
    }

    /** @return the placer's name, or null (None) */
    public String placer() {
        return placer_;
    }

    public void setPlacer(PlayerEntity p) {
        if (placer_ == null) {
            TreeSet<String> set = new TreeSet<>(whitelist_);
            set.add(p.getName().getString());
            whitelist_ = Collections.unmodifiableSortedSet(set);
            placer_ = p.getName().getString();
        }
    }

    private void send(String channel, Object... args) {
        if (getWorld().isClient) {
            NetworkMessage.sendToServer(this, channel, args);
        } else {
            NetworkMessage.sendToAllAround(TargetPoints.convert(this, 15), this, channel, args);
        }
    }

    private boolean cost() {
        if ((energy -= range_ * range_) > 0) {
            return true;
        }
        energy = 0;
        return false;
    }

    private void sync() {
        assert !getWorld().isClient;

        send(MSG_SYNC, range(), enabled(), whitelist().toArray(new String[0]));
    }

    @Override
    public void update() {
        super.update();
        scheduler.runTick();
        if (!world.isClient) {
            ItemStack stack = this.getStack(SLOT_BATTERY);
            if (stack != null && EnergyItemHelper.isSupported(stack)) {
                double gain = EnergyItemHelper.pull(stack, Math.min(getMaxEnergy() - getEnergy(), getBandwidth()), false);
                this.injectEnergy(gain);
            }
        }
    }

    @Listener(channel=MSG_SYNC, side=Side.CLIENT)
    private void hSync(double range2, boolean enabled2, String[] whitelist2) {
        range_ = range2;
        enabled_ = enabled2;
        whitelist_ = Collections.unmodifiableSortedSet(new TreeSet<>(Arrays.asList(whitelist2)));
    }

    // Network-cross modifiers
    private Future<Object> signalFuture(Runnable cb) {
        return Future.create(t -> cb.run());
    }

    public void setRangeClient(double value, Runnable callback) {
        send(MSG_UPDATE_RANGE, value, signalFuture(callback));
    }

    public void setEnabledClient(boolean value, Runnable callback) {
        send(MSG_UPDATE_ENABLED, value, signalFuture(callback));
    }

    public void setWhitelistClient(Iterable<String> value, Runnable callback) {
        List<String> list = new java.util.ArrayList<>();
        value.forEach(list::add);
        send(MSG_UPDATE_WHITELIST, list.toArray(new String[0]), signalFuture(callback));
    }

    @Listener(channel=MSG_UPDATE_RANGE, side=Side.SERVER)
    private void hSetRange(double value, Future<Boolean> fut) {
        range_ = MathUtils.clampd(minRange, maxRange, value);
        fut.sendResult(true);
    }

    @Listener(channel=MSG_UPDATE_ENABLED, side=Side.SERVER)
    private void hSetEnabled(boolean value, Future<Boolean> fut) {
        enabled_ = value;
        fut.sendResult(true);
    }

    @Listener(channel=MSG_UPDATE_WHITELIST, side=Side.SERVER)
    private void hSetWhitelist(String[] value, Future<Boolean> fut) {
        whitelist_ = Collections.unmodifiableSortedSet(new TreeSet<>(Arrays.asList(value)));
        fut.sendResult(true);
    }

    @Override
    protected void readNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(tag, registries);
        enabled_ = tag.getBoolean("enabled_");
        if (tag.contains("whitelist_"))
            whitelist_ = Collections.unmodifiableSortedSet(
                    new TreeSet<>(Arrays.asList(NBTS11n.readBase(tag.get("whitelist_"), String[].class))));
        range_ = tag.getFloat("range_");
    }

    @Override
    protected void writeNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(tag, registries);
        tag.putBoolean("enabled_", enabled_);
        tag.put("whitelist_", NBTS11n.writeBase(whitelist().toArray(new String[0])));
        tag.putFloat("range_", (float) range_);
    }

    /** Client: the block is re-rendered with its actual state (on) after a sync. */
    @Override
    protected void onSync() {
        BlockState state = getWorld().getBlockState(pos);
        if (state.getBlock() instanceof BlockAbilityInterferer) {
            BlockState actual = BlockAbilityInterferer.getActualState(state, this);
            if (actual != state) {
                getWorld().setBlockState(pos, actual, Block.NOTIFY_LISTENERS);
            }
        }
    }

    @Override
    public int[] getAvailableSlots(Direction side) {
        return new int[] { SLOT_BATTERY };
    }

    @Override
    public boolean canInsert(int index, ItemStack itemStackIn, Direction direction) {
        return this.isValid(index, itemStackIn);
    }

    @Override
    public boolean canExtract(int index, ItemStack stack, Direction direction) {
        return false;
    }
}
