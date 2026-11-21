package cn.lambdalib2.registry.mc;

import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.renderhook.EntityDummy;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/**
 * Entity types of LambdaLib2's own (client side only) entities. 1.12 allowed spawning unregistered entities on the
 * client; 1.21 needs an EntityType for every entity, so they are registered (and never spawned server side).
 */
public final class LL2EntityTypes {

    private LL2EntityTypes() {}

    public static final EntityType<Particle> PARTICLE = EntityType.Builder.<Particle>create(Particle::new, SpawnGroup.MISC)
            .dimensions(0.25f, 0.25f).disableSaving().disableSummon().maxTrackingRange(0).build("particle");

    public static final EntityType<EntityDummy> DUMMY = EntityType.Builder.<EntityDummy>create(EntityDummy::new, SpawnGroup.MISC)
            .dimensions(0.1f, 0.1f).disableSaving().disableSummon().maxTrackingRange(0).build("dummy");

    public static void register() {
        Registry.register(Registries.ENTITY_TYPE, Identifier.of("lambdalib2", "particle"), PARTICLE);
        Registry.register(Registries.ENTITY_TYPE, Identifier.of("lambdalib2", "dummy"), DUMMY);
    }
}
