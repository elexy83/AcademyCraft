package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side electric arc visual. Placed at player eye pos, oriented by look direction.
 * Length and duration configurable by skill code.
 * Original: EntityArc.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityArc extends LocalEntity {

    public double length  = 20.0;
    public boolean lengthFixed = true;
    public int life = 10;

    private boolean firstTick = true;

    public EntityArc(EntityType<?> type, World world) {
        super(type, world);
    }

    public EntityArc(EntityType<?> type, PlayerEntity player) {
        super(type, player.getWorld());
        Vec3d eyePos = player.getEyePos();
        setPosition(eyePos.x, eyePos.y, eyePos.z);
        setYaw(player.getYaw());
        setPitch(player.getPitch());
    }

    public void setFromTo(Vec3d from, Vec3d to) {
        setPosition(from.x, from.y, from.z);
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        setYaw((float)(-Math.atan2(dx, dz) * 180 / Math.PI));
        setPitch((float)(-Math.atan2(dy, Math.sqrt(dx*dx + dz*dz)) * 180 / Math.PI));
        length = Math.sqrt(dx*dx + dy*dy + dz*dz);
    }

    @Override
    public void tick() {
        super.tick();
        if (age >= life) discard();
        // TODO: arc texture wiggle — needs ArcFactory port
    }
}
