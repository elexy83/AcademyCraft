package cn.academy.entity;

import cn.academy.datapart.AbilityData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Client-side teleport destination marker.
 * Shown at the would-be teleport position while the player holds the MarkTeleport key.
 * Original: EntityTPMarking.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityTPMarking extends LocalEntity {

    public final PlayerEntity player;
    public final AbilityData data;
    public boolean available = true;

    public EntityTPMarking(EntityType<?> type, World world) {
        super(type, world);
        this.player = null;
        this.data   = null;
    }

    public EntityTPMarking(EntityType<?> type, PlayerEntity player) {
        super(type, player.getWorld());
        this.player = player;
        this.data   = AbilityData.get(player);
        setPosition(player.getPos());
    }

    @Override
    public void tick() {
        super.tick();
        if (player != null) {
            setYaw(player.getYaw());
            setPitch(player.getPitch());
        }
        // TODO: spawn TPParticleFactory particles each tick
    }

    public double getDistanceToPlayer() {
        if (player == null) return 0;
        return this.getPos().distanceTo(player.getPos());
    }
}
