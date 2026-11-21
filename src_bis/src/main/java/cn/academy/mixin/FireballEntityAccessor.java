package cn.academy.mixin;

import net.minecraft.entity.projectile.FireballEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * EntityLargeFireball#explosionPower (public in 1.12) for VecDeviation / VecReflection.
 */
@Mixin(FireballEntity.class)
public interface FireballEntityAccessor {

    @Accessor("explosionPower")
    int ac$getExplosionPower();

}
