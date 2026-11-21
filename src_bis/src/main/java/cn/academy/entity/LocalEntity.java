package cn.academy.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * An entity that only exists locally (client side effect entity), never saved.
 */
public class LocalEntity extends Entity {

    public LocalEntity(EntityType<?> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) { }

}
