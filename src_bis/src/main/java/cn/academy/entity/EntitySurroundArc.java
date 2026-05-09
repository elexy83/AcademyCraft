package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Client-side electric arc that surrounds an entity.
 * Follows the target entity position every tick.
 * Original: EntitySurroundArc.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntitySurroundArc extends LocalEntity {

    /** Arc appearance preset. Stub — ArcFactory not yet ported. */
    public enum ArcType { THIN, NORMAL, BOLD }

    public int life = 100;
    public boolean draw = true;

    private ArcType arcType = ArcType.BOLD;
    private Entity followEntity;

    public EntitySurroundArc(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntitySurroundArc(EntityType<?> type, Entity follow) {
        super(type, follow.getWorld());
        this.followEntity = follow;
        setPosition(follow.getX(), follow.getY(), follow.getZ());
    }

    public EntitySurroundArc setArcType(ArcType type) {
        this.arcType = type;
        return this;
    }

    public ArcType getArcType() { return arcType; }

    @Override
    public void tick() {
        super.tick();
        if (followEntity != null) {
            setPosition(followEntity.getX(), followEntity.getY(), followEntity.getZ());
            if (followEntity instanceof PlayerEntity p)
                setYaw(p.headYaw);
        }
        if (age >= life) discard();
        // TODO: spawn/tick arc geometry — needs ArcFactory port
    }
}
