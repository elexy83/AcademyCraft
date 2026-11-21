package cn.academy.entity;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.event.ConfigModifyEvent;
import cn.academy.item.ItemCoin;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.PlayerUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.MotionHandler;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * An entity representing a coin being thrown.
 * @author KSkun
 */
public class EntityCoinThrowing extends EntityAdvanced {

    public static boolean PLAY_HEADS_OR_TAILS;

    static {
        NetworkS11n.addDirect(EntityCoinThrowing.class, new NetworkS11n.NetS11nAdaptor<EntityCoinThrowing>() {
            @Override
            public void write(ByteBuf buf, EntityCoinThrowing obj) {
                NetworkS11n.serializeWithHint(buf, obj.player, PlayerEntity.class);
            }

            @Override
            public EntityCoinThrowing read(ByteBuf buf) {
                return ItemCoin.getPlayerCoin(NetworkS11n.deserializeWithHint(buf, PlayerEntity.class));
            }
        });
    }

    double yOffset = 0.6;

    private class KeepPosition extends MotionHandler<EntityCoinThrowing> {

        public KeepPosition() {}

        @Override
        public void onUpdate() {
            if (EntityCoinThrowing.this.player != null) {
                setPos(player.getX(), getY(), player.getZ());
                if ((getY() < player.getY() && getVelocity().y < 0) || age > MAXLIFE) {
                    finishThrowing();
                }
            }
            maxHt = Math.max(maxHt, getY());
        }

        @Override
        public String getID() {
            return "kip";
        }

        @Override
        public void onStart() {}
    }

    private static final int MAXLIFE = 120;
    private static final double INITVEL = 0.92;

    private float initHt;
    private double maxHt;
    public PlayerEntity player;
    public ItemStack stack;
    public Vec3d axis;
    public boolean isSync = false;

    /** readFromNBT of 1.12 killed the coin and dropped it as an item: done on its first tick (see {@link #readNbt}). */
    private boolean loadedFromNbt;

    public EntityCoinThrowing(EntityType<? extends EntityCoinThrowing> type, World world) {
        super(type, world);
        isSync = true;
        setup();
    }

    public EntityCoinThrowing(PlayerEntity player, ItemStack is) {
        super(ACEntities.COIN_THROWING, player.getWorld());
        this.stack = is;
        this.player = player;
        this.initHt = (float) player.getY();
        setPosition(player.getX(), player.getY(), player.getZ());
        setVelocity(0, player.getVelocity().y, 0);
        setup();
        this.ignoreCameraFrustum = true;
    }

    @Override
    public void tick() {
        if (loadedFromNbt) {
            discard();
            getWorld().spawnEntity(new ItemEntity(getWorld(), getX(), getY(), getZ(), new ItemStack(ACItems.coin)));
            return;
        }
        if (getWorld().isClient && isSync)
            discard();
        super.tick();
    }

    private void setup() {
        Rigidbody rb = new Rigidbody();
        rb.gravity = 0.06;
        this.addMotionHandler(rb);
        this.addMotionHandler(new KeepPosition());
        setVelocity(getVelocity().add(0, INITVEL, 0));
        axis = new Vec3d(.1 + random.nextDouble(), random.nextDouble(), random.nextDouble());
        // setSize(0.2, 0.2): dimensions of the entity type
    }

    void finishThrowing() {
        // Back into the player's inventory
        if (!getWorld().isClient && !player.getAbilities().creativeMode) {
            ItemStack equipped = player.getMainHandStack();
            if (equipped.isEmpty()) {
                player.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ACItems.coin));
            } else if (equipped.getItem() == ACItems.coin && equipped.getCount() < equipped.getMaxCount()) {
                equipped.setCount(equipped.getCount() + 1);
                player.getInventory().markDirty();
            } else if (PlayerUtils.mergeStackable(player.getInventory(), new ItemStack(ACItems.coin)) == 0) {
                ;
            } else {
                getWorld().spawnEntity(new ItemEntity(getWorld(), player.getX(), player.getY()
                    + yOffset, player.getZ(), new ItemStack(ACItems.coin)));
            }
        }
        if (getWorld().isClient && PLAY_HEADS_OR_TAILS) {
            player.sendMessage(Text.translatable("ac.headsOrTails." + RandUtils.nextInt(2)));
        }
        discard();
    }

    public double getProgress() {
        double motionY = getVelocity().y;
        if (motionY > 0) { //Throwing up
            return (INITVEL - motionY) / INITVEL * 0.5;
        } else {
            return Math.min(1.0, 0.5 + ((maxHt - getY()) / (maxHt - initHt)) * 0.5);
        }
    }

    /**
     * readFromNBT of 1.12: a saved coin turns back into a coin item. The removal is delayed to the first tick, as 1.21
     * doesn't expect an entity to be removed (or other entities to be spawned) while it's being loaded.
     */
    @Override
    public void readNbt(NbtCompound tag) {
        super.readNbt(tag);
        loadedFromNbt = true;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound p_70037_1_) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound p_70014_1_) {
    }

    public enum EventListener {
        instance;

        /** FMLInitializationEvent callback of the original. */
        public static void init() {
            PLAY_HEADS_OR_TAILS = AcademyCraft.config.getBoolean("headsOrTails",
                "generic", false, "Show heads or tails after throwing a coin.");
            MinecraftForge.EVENT_BUS.register(instance);
        }

        @SubscribeEvent
        public void onConfigModified(ConfigModifyEvent e) {
            PLAY_HEADS_OR_TAILS = AcademyCraft.config.getBoolean("headsOrTails",
                "generic", false, "Show heads or tails after throwing a coin.");
        }
    }

}
