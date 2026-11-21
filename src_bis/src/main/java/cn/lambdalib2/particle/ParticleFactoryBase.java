package cn.lambdalib2.particle;

import net.minecraft.world.World;

/**
 * Port of LambdaLib2 ParticleFactoryBase (client only).
 * Port note: the original recycled dead Particle entities through a pool; 1.21 entities can't be re-added once
 * removed, so a fresh Particle is created each time (same visual result).
 */
public abstract class ParticleFactoryBase {

    public abstract Particle next(World world);

    protected final Particle queryParticle(World world) {
        return new Particle(world);
    }

}
