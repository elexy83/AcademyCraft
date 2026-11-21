package cn.lambdalib2.mixin;

import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.IEntityDataHolder;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Holds the LambdaLib2 {@link EntityData} of the entity and stores it in NBT (replaces the Forge capability).
 */
@Mixin(Entity.class)
public abstract class EntityMixin implements IEntityDataHolder {

    @Unique
    private EntityData<?> ll2$entityData;

    /** Entity#customEntityData of Forge (Entity#getEntityData), saved as "ForgeData" */
    @Unique
    private NbtCompound ll2$forgeData;

    @Override
    public NbtCompound ll2$getForgeData() {
        if (ll2$forgeData == null) {
            ll2$forgeData = new NbtCompound();
        }
        return ll2$forgeData;
    }

    @Override
    public EntityData<?> ll2$getEntityData() {
        return ll2$entityData;
    }

    @Override
    public void ll2$setEntityData(EntityData<?> data) {
        ll2$entityData = data;
    }

    @Inject(method = "writeNbt", at = @At("RETURN"))
    private void ll2$writeNbt(NbtCompound nbt, CallbackInfoReturnable<NbtCompound> cir) {
        EntityData.onWriteNBT((Entity) (Object) this, nbt);
        if (ll2$forgeData != null) {
            nbt.put("ForgeData", ll2$forgeData);
        }
    }

    @Inject(method = "readNbt", at = @At("TAIL"))
    private void ll2$readNbt(NbtCompound nbt, CallbackInfo ci) {
        EntityData.onReadNBT((Entity) (Object) this, nbt);
        if (nbt.contains("ForgeData")) {
            ll2$forgeData = nbt.getCompound("ForgeData");
        }
    }
}
