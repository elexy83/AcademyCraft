package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Client-side railgun beam visual with sub-arc lightning effect.
 * Original: EntityRailgunFX.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityRailgunFX extends EntityRayBase {

    public EntityRailgunFX(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntityRailgunFX(EntityType<?> type, PlayerEntity player, double rayLength) {
        super(type, player);
        setPosition(player.getX(), player.getEyeY(), player.getZ());
        setYaw(player.getYaw());
        setPitch(player.getPitch());
        this.life             = 50;
        this.blendInTime      = 150;
        this.widthShrinkTime  = 800;
        this.widthWiggleRadius = 0.3;
        this.maxWiggleSpeed   = 0.8;
        this.blendOutTime     = 1000;
        this.length           = rayLength;
    }
}
