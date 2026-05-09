package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Short arc burst effect played when Body Intensify activates.
 * Generates arc pulses at different heights in quick succession.
 * Original: EntityIntensifyEffect.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityIntensifyEffect extends EntitySurroundArc {

    public EntityIntensifyEffect(EntityType<?> type, World world) {
        super(type, world);
        setArcType(ArcType.THIN);
        this.life = 15;
    }

    public EntityIntensifyEffect(EntityType<?> type, PlayerEntity player) {
        super(type, player);
        setArcType(ArcType.THIN);
        this.life = 15;
        // TODO: schedule arc pulses at heights [2, 1.8, 1.5, 1, 0.5, 0, -0.1]
        // once ArcFactory is ported (see EntitySurroundArc TODO)
    }
}
