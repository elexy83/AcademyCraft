package cn.lambdalib2.util;

import cn.lambdalib2.datapart.IEntityDataHolder;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;

/**
 * Entity#getEntityData of Forge 1.12: an NBT compound of any entity, saved with it as "ForgeData".
 */
public final class ForgeEntityData {

    private ForgeEntityData() {}

    public static NbtCompound get(Entity entity) {
        return ((IEntityDataHolder) entity).ll2$getForgeData();
    }

}
