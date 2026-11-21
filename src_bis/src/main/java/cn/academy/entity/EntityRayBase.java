package cn.academy.entity;

import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Represents a ray-like entity (client only).
 * @author WeAthFolD
 */
public class EntityRayBase extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass, IRay {

    PlayerEntity spawner;

    public int life = 30;

    public long blendInTime = 100;

    public long blendOutTime = 300;

    public long widthShrinkTime = 300;

    public double length = 15.0;

    public double widthWiggleRadius = 0.1;

    public double maxWiggleSpeed = 0.4;

    public double widthWiggle = 0.0;

    public double glowWiggleRadius = 0.1;

    public double maxGlowWiggleSpeed = 0.4;

    public double glowWiggle = 0.0;

    public boolean viewOptimize = true;

    double lastFrame = 0;

    double creationTime;

    public EntityRayBase(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        spawner = player;
    }

    public EntityRayBase(EntityType<?> type, World world) {
        super(type, world);
        creationTime = GameTimer.getTime();
        ignoreCameraFrustum = true;
    }

    public void setFromTo(Vec3d from, Vec3d to) {
        setFromTo(from.x, from.y, from.z, to.x, to.y, to.z);
    }

    public void setFromTo(double x0, double y0, double z0, double x1, double y1, double z1) {
        setPosition(x0, y0, z0);

        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double dxzsq = dx * dx + dz * dz;
        setYaw((float) (-Math.atan2(dx, dz) * 180 / Math.PI));
        setPitch((float) (-Math.atan2(dy, Math.sqrt(dxzsq)) * 180 / Math.PI));
        length = Math.sqrt(dxzsq + dy * dy);
    }

    @Override
    protected void onFirstUpdate() {
        executeAfter((Entity target) -> discard(), life);
    }

    protected long getDeltaTime() {
        return (long) ((GameTimer.getTime() - creationTime) * 1000);
    }

    @Override
    public double getLength() {
        long dt = getDeltaTime();
        return (dt < blendInTime ? (double) dt / blendInTime : 1) * length;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        setPos(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {
        tag.putDouble("x", getX());
        tag.putDouble("y", getY());
        tag.putDouble("z", getZ());
    }

    public long getLifeMS() {
        return life * 50;
    }

    @Override
    public double getAlpha() {
        long dt = getDeltaTime();
        long lifeMS = getLifeMS();
        return dt > lifeMS - blendOutTime ? 1 - (double) (dt + blendOutTime - lifeMS) / blendOutTime : 1.0;
    }

    @Override
    public double getRayWidth() {
        long dt = getDeltaTime();
        long lifeMS = getLifeMS();
        return widthWiggle +
            (dt > lifeMS - widthShrinkTime ? 1 - (double) (dt + widthShrinkTime - lifeMS) / widthShrinkTime : 1.0);
    }

    @Override
    public boolean needsViewOptimize() {
        return viewOptimize;
    }

    @Override
    public double getStartFix() {
        return 0.0;
    }

    @Override
    public void onRenderTick() {
        double time = GameTimer.getTime();
        if (lastFrame != 0) {
            long dt = (long) ((time - lastFrame) * 1000);
            widthWiggle += dt * RandUtils.ranged(-maxWiggleSpeed, maxWiggleSpeed) / 1000.0;
            if (widthWiggle > widthWiggleRadius)
                widthWiggle = widthWiggleRadius;
            if (widthWiggle < 0)
                widthWiggle = 0;

            glowWiggle += dt * RandUtils.ranged(-maxGlowWiggleSpeed, maxGlowWiggleSpeed) / 1000.0;
            if (glowWiggle > glowWiggleRadius)
                glowWiggle = glowWiggleRadius;
            if (glowWiggle < 0)
                glowWiggle = 0;
        }

        lastFrame = GameTimer.getTime();
    }

    @Override
    public Vec3d getRayPosition() {
        return getPos();
    }

    @Override
    public double getGlowAlpha() {
        return (1 - glowWiggleRadius + glowWiggle) * getAlpha();
    }

    @Override
    public PlayerEntity getPlayer() {
        return spawner;
    }

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
