package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Base for client-side ray/beam visual entities.
 * Only ever spawned on the client — discards on NBT read.
 *
 * Port notes:
 * - EntityAdvanced + GameTimer replaced with tick-based timing.
 * - @SideOnly(Side.CLIENT) → @Environment(EnvType.CLIENT).
 * - posX/Y/Z → getX/Y/Z().
 * - ignoreFrustumCheck → ignoreCameraFrustum.
 * Original: EntityRayBase.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityRayBase extends LocalEntity {

    public PlayerEntity spawner;

    public int life = 30;
    public long blendInTime   = 100;
    public long blendOutTime  = 300;
    public long widthShrinkTime = 300;
    public double length = 15.0;

    public double widthWiggleRadius = 0.1;
    public double maxWiggleSpeed    = 0.4;
    public double widthWiggle       = 0.0;

    public double glowWiggleRadius = 0.1;
    public double maxGlowWiggleSpeed = 0.4;
    public double glowWiggle = 0.0;

    private boolean firstTick = true;
    private long creationTimeMs;

    public EntityRayBase(EntityType<?> type, World world) {
        super(type, world);
        creationTimeMs = System.currentTimeMillis();
    }

    public EntityRayBase(EntityType<?> type, PlayerEntity player) {
        this(type, player.getWorld());
        this.spawner = player;
    }

    public void setFromTo(Vec3d from, Vec3d to) {
        setFromTo(from.x, from.y, from.z, to.x, to.y, to.z);
    }

    public void setFromTo(double x0, double y0, double z0, double x1, double y1, double z1) {
        setPosition(x0, y0, z0);
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double dxzsq = dx * dx + dz * dz;
        setYaw((float)(-Math.atan2(dx, dz) * 180 / Math.PI));
        setPitch((float)(-Math.atan2(dy, Math.sqrt(dxzsq)) * 180 / Math.PI));
        length = Math.sqrt(dxzsq + dy * dy);
    }

    @Override
    public void tick() {
        super.tick();
        if (firstTick) {
            onFirstTick();
            firstTick = false;
        }
        if (age >= life) discard();
    }

    protected void onFirstTick() {}

    protected long getDeltaTimeMs() {
        return System.currentTimeMillis() - creationTimeMs;
    }

    public long getLifeMs() {
        return life * 50L;
    }

    public double getRenderLength() {
        long dt = getDeltaTimeMs();
        return (dt < blendInTime ? (double) dt / blendInTime : 1.0) * length;
    }

    public double getRenderAlpha() {
        long dt = getDeltaTimeMs();
        long lifeMs = getLifeMs();
        return dt > lifeMs - blendOutTime
                ? 1.0 - (double)(dt + blendOutTime - lifeMs) / blendOutTime
                : 1.0;
    }

    public double getRenderWidth() {
        long dt = getDeltaTimeMs();
        long lifeMs = getLifeMs();
        return widthWiggle
                + (dt > lifeMs - widthShrinkTime
                   ? 1.0 - (double)(dt + widthShrinkTime - lifeMs) / widthShrinkTime
                   : 1.0);
    }

    public PlayerEntity getSpawnerPlayer() {
        return spawner;
    }
}
