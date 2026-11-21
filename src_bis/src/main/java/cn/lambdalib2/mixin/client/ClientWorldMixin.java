package cn.lambdalib2.mixin.client;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.profiler.Profiler;
import net.minecraft.world.MutableWorldProperties;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * 1.12's WorldClient#spawnEntity added the entity to the client world: the original code spawns all its client side
 * effect entities this way. In 1.21 ClientWorld inherits ModifiableWorld#spawnEntity, which does nothing, so it is
 * overridden here (the mixin extends World so that the override is remapped).
 * Local entities get negative ids so they can never clash with entities sent by a remote server.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin extends World {

    @Unique
    private static final AtomicInteger ll2$localIds = new AtomicInteger(-1_000_000);

    protected ClientWorldMixin(MutableWorldProperties properties, RegistryKey<World> registryRef,
                               DynamicRegistryManager registryManager, RegistryEntry<DimensionType> dimensionEntry,
                               Supplier<Profiler> profiler, boolean isClient, boolean debugWorld, long biomeAccess,
                               int maxChainedNeighborUpdates) {
        super(properties, registryRef, registryManager, dimensionEntry, profiler, isClient, debugWorld, biomeAccess,
                maxChainedNeighborUpdates);
    }

    @Override
    public boolean spawnEntity(Entity entity) {
        entity.setId(ll2$localIds.decrementAndGet());
        ((ClientWorld) (Object) this).addEntity(entity);
        return true;
    }
}
