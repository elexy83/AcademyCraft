package cn.academy.entity;

import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only) setSize(SIZE, SIZE): dimensions of the entity type.
 */
public class EntityDiamondShield extends EntityAdvanced implements IRenderPass
{
    public static final float SIZE = 1.8f;

    final PlayerEntity player;

    public EntityDiamondShield(EntityType<? extends EntityDiamondShield> type, World world) {
        super(type, world);
        player = null;
    }

    public EntityDiamondShield(PlayerEntity _player) {
        super(ACEntities.DIAMOND_SHIELD, _player.getWorld());
        player = _player;
        setPosition(player.getX(), player.getY(), player.getZ());
        ignoreCameraFrustum = true;
        updatePos();
    }

    @Override
    public void tick() {
        super.tick();
        updatePos();
    }

    private void updatePos() {
        Vec3d pos =
            VecUtils.add(player.getPos().add(0, 1.1, 0), VecUtils.multiply(player.getRotationVector(), 1));
        // posX = ... of 1.12 (the bounding box isn't moved)
        this.setPos(pos.x, pos.y, pos.z);
        this.setYaw(player.getHeadYaw());
        this.setPitch(player.getPitch());
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {}

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
