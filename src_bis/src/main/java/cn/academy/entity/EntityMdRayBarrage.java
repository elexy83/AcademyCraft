package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Barrage of small rays rendered from a single origin point.
 * Each SubRay stores yaw/pitch offsets relative to the entity's look direction.
 * Original: EntityMdRayBarrage.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMdRayBarrage extends EntityRayBase {

    public static class SubRay {
        public final float yawOffset;
        public final float pitchOffset;

        SubRay() {
            float range = 50 + (float)(Math.random() * 10);
            yawOffset   = -range + (float)(Math.random() * range * 2f);
            pitchOffset = -range / 2f + (float)(Math.random() * range);
        }
    }

    public final SubRay[] subrays;

    public EntityMdRayBarrage(EntityType<?> type, World world) {
        super(type, world);
        this.life = 50;
        int count = 25 + (int)(Math.random() * 5);
        subrays = new SubRay[count];
        for (int i = 0; i < count; i++) subrays[i] = new SubRay();
    }

    public EntityMdRayBarrage(EntityType<?> type, World world,
                               double x, double y, double z, float yaw, float pitch) {
        this(type, world);
        setPosition(x, y, z);
        setYaw(yaw);
        setPitch(pitch);
    }

    public boolean needsViewOptimize() {
        return false;
    }
}
