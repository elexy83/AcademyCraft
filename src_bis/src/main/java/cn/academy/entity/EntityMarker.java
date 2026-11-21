package cn.academy.entity;

import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * @author WeathFolD
 * <p>
 * (client only) The skills set the width / height fields of 1.12's Entity (the bounding box wasn't moved): they are
 * fields of the marker, read by its renderer (1.12's default size 0.6 x 1.8, setSize(0.5f, 0.5f) for an entity's
 * marker). readEntityFromNBT of 1.12 killed the marker: client only, never saved.
 */
public class EntityMarker extends EntityAdvanced
{
    public Entity target = null;
    public Color color = Colors.white();
    public boolean ignoreDepth = false;

    /** Entity#width / height of 1.12 */
    public float width = 0.6f, height = 1.8f;

    public EntityMarker(Entity entity) {
        this(entity.getWorld());
        setPosition(entity.getX(), entity.getY(), entity.getZ());
        width = height = 0.5f; // setSize(0.5f, 0.5f)
        target = entity;
    }

    public EntityMarker(World world) {
        this(ACEntities.MARKER, world);
    }

    public EntityMarker(EntityType<? extends EntityMarker> type, World world) {
        super(type, world);
    }

    @Override
    public void tick() {
        super.tick();
        if (target != null)
            setPosition(target.getX(), target.getY(), target.getZ());
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {
    }
}
