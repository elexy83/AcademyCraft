package cn.lambdalib2.renderhook;

import cn.lambdalib2.registry.mc.LL2EntityTypes;
import cn.lambdalib2.util.ViewOptimize.IAssociatePlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 EntityDummy (client only): an entity following a player to draw its render hooks.
 */
public class EntityDummy extends Entity implements cn.lambdalib2.render.mc.IRenderPass, IAssociatePlayer {

    PlayerEntity player;
    DummyRenderData data;

    boolean set;
    float lastRotationYaw, lastRotationYawHead, rotationYawHead;
    float lastRotationPitch;

    public EntityDummy(EntityType<? extends EntityDummy> type, World world) {
        super(type, world);
    }

    public EntityDummy(DummyRenderData _data) {
        super(LL2EntityTypes.DUMMY, _data.getEntity().getWorld());
        data = _data;
        player = _data.getEntity();
        ignoreCameraFrustum = true;
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
    }

    @Override
    public void tick() {
        if (player == null) {
            discard();
            return;
        }
        if (!set) {
            set = true;
            lastRotationYaw = player.bodyYaw;
            lastRotationYawHead = player.getHeadYaw();
            lastRotationPitch = player.getPitch();
        } else {
            lastRotationYaw = getYaw();
            lastRotationYawHead = rotationYawHead;
            lastRotationPitch = getPitch();
        }

        setPos(player.getX(), player.getY(), player.getZ());
        setYaw(player.bodyYaw);
        rotationYawHead = player.getHeadYaw();
        setPitch(player.getPitch());
    }

    @Override
    public PlayerEntity getPlayer() {
        return player;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound t) {}

    @Override
    protected void writeCustomDataToNbt(NbtCompound t) {}

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
