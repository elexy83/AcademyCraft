package cn.academy.robot;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The net of a security robot wrapped around what it caught (client only effect, never saved): follows its target for
 * the time it is held.
 */
public class EntityNetWrap extends Entity implements IRenderPass {

    public Entity target;
    public int life = EntityRobotNet.HOLD_TICKS;

    public EntityNetWrap(EntityType<? extends EntityNetWrap> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityNetWrap(World world, Entity target, int life) {
        this(ACEntities.NET_WRAP, world);
        this.target = target;
        this.life = life;
        setPosition(target.getPos());
    }

    @Override
    public void tick() {
        super.tick();
        if (target == null || target.isRemoved() || age > life) {
            discard();
            return;
        }
        setPosition(target.getPos());
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public boolean shouldRender(double distance) {
        return distance < 64 * 64;
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
