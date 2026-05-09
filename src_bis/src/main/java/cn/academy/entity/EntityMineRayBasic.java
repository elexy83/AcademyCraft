package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side mining ray (basic) that follows the spawner player's look direction.
 * Persists until explicitly discarded by skill code.
 * Original: EntityMineRayBasic.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMineRayBasic extends EntityRayBase {

    public EntityMineRayBasic(EntityType<?> type, World world) {
        super(type, world);
        this.blendInTime  = 200;
        this.blendOutTime = 400;
        this.life         = 233333;
        this.length       = 15.0;
    }

    public EntityMineRayBasic(EntityType<?> type, PlayerEntity player) {
        super(type, player);
        this.blendInTime  = 200;
        this.blendOutTime = 400;
        this.life         = 233333;
        this.length       = 15.0;
        updateFromPlayer();
    }

    @Override
    public void tick() {
        super.tick();
        updateFromPlayer();
    }

    protected void updateFromPlayer() {
        if (spawner == null) return;
        Vec3d eye = spawner.getEyePos();
        Vec3d end = eye.add(spawner.getRotationVec(1.0f).normalize().multiply(15));
        setFromTo(eye, end);
    }
}
