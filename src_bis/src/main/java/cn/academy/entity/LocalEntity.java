package cn.academy.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * Base for client-only visual entities. Discards on NBT read (never persisted server-side).
 * Original: LocalEntity.java (Forge 1.12.2)
 */
public class LocalEntity extends Entity {

    public LocalEntity(EntityType<?> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
    }

    @Override
    protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
