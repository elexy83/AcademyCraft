package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side visual for the Meltdowner beam.
 * Spawned from skill client-side after MSG_PERFORM.
 * Original: EntityMDRay.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMDRay extends EntityRayBase {

    public EntityMDRay(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntityMDRay(EntityType<?> type, PlayerEntity spawner, double rayLength) {
        super(type, spawner);
        Vec3d eyePos = spawner.getEyePos();
        Vec3d look   = spawner.getRotationVec(1.0f);
        Vec3d end    = spawner.getPos().add(look.multiply(rayLength));
        setFromTo(eyePos, end);
        this.blendInTime    = 200;
        this.blendOutTime   = 700;
        this.life           = 50;
        this.length         = rayLength;
    }

    @Override
    public void tick() {
        super.tick();
        // TODO: spawn MdParticle along ray — needs particle factory port
    }
}
