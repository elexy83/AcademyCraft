package cn.academy.mixin;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.mob.CreeperEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** EntityCreeper.POWERED of 1.12, read by reflection in EMDamageHelper. */
@Mixin(CreeperEntity.class)
public interface CreeperEntityAccessor {

    @Accessor("CHARGED")
    static TrackedData<Boolean> ac$getCharged() {
        throw new AssertionError();
    }
}
