package cn.lambdalib2.datapart;

/**
 * Injected into {@link net.minecraft.entity.Entity} by mixin; replaces the Forge capability that held the EntityData.
 */
public interface IEntityDataHolder {

    EntityData<?> ll2$getEntityData();

    void ll2$setEntityData(EntityData<?> data);

    /** Entity#getEntityData of Forge: an NBT compound saved with the entity ("ForgeData"). */
    net.minecraft.nbt.NbtCompound ll2$getForgeData();

}
