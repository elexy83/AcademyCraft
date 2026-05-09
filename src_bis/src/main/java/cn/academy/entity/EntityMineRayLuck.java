package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side mining ray (luck variant) — uses fortune-tinted particles when rendered.
 * Original: EntityMineRayLuck.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMineRayLuck extends EntityRayBase {

    public EntityMineRayLuck(EntityType<?> type, World world) {
        super(type, world);
        this.blendInTime  = 200;
        this.blendOutTime = 400;
        this.life         = 233333;
        this.length       = 15.0;
    }

    public EntityMineRayLuck(EntityType<?> type, PlayerEntity player) {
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

    private void updateFromPlayer() {
        if (spawner == null) return;
        Vec3d start = new Vec3d(spawner.getX(), spawner.getY() + 1.55, spawner.getZ());
        Vec3d end   = start.add(spawner.getRotationVec(1.0f).normalize().multiply(15));
        setFromTo(start, end);
    }
}
