package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Single pre-barrage ray that plays before the main RayBarrage scatter.
 * Original: EntityBarrageRayPre.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityBarrageRayPre extends EntityRayBase {

    public EntityBarrageRayPre(EntityType<?> type, World world) {
        super(type, world);
        this.blendInTime  = 200;
        this.blendOutTime = 400;
        this.life         = 30;
        this.length       = 15.0;
    }

    public EntityBarrageRayPre(EntityType<?> type, World world, boolean hit) {
        this(type, world);
        this.life = hit ? 50 : 30;
    }

    @Override
    public double getRenderWidth() {
        long dt       = getDeltaTimeMs();
        long lifeMs   = getLifeMs();
        long blendTime = 500;
        if (dt > lifeMs - blendTime) {
            return Math.max(0.0, 1.0 - (double)(dt - (lifeMs - blendTime)) / blendTime);
        }
        return 1.0;
    }
}
