package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Small Meltdowner ray visual (used by ElectronMissile barrage).
 * Original: EntityMdRaySmall.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMdRaySmall extends EntityRayBase {

    public EntityMdRaySmall(EntityType<?> type, World world) {
        super(type, world);
        this.blendInTime  = 200;
        this.blendOutTime = 400;
        this.life         = 14;
        this.length       = 15.0;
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
