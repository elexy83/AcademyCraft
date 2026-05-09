package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Client-side marker entity that follows a target entity.
 * Used by FleshRipping and ShiftTeleport for visual targeting.
 * Original: EntityMarker.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMarker extends LocalEntity {

    public Entity target = null;

    public EntityMarker(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntityMarker(EntityType<?> type, Entity targetEntity) {
        super(type, targetEntity.getWorld());
        setPosition(targetEntity.getPos());
        this.target = targetEntity;
    }

    @Override
    public void tick() {
        super.tick();
        if (target != null) {
            setPosition(target.getPos());
        }
    }
}
