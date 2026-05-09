package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side diamond shield visual floating in front of the caster.
 * Follows player position and look direction each tick.
 * Original: EntityDiamondShield.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityDiamondShield extends LocalEntity {

    public static final float SIZE = 1.8f;

    private final PlayerEntity player;

    public EntityDiamondShield(EntityType<?> type, World world) {
        super(type, world);
        this.player = null;
    }

    public EntityDiamondShield(EntityType<?> type, PlayerEntity player) {
        super(type, player.getWorld());
        this.player = player;
        updatePos();
    }

    @Override
    public void tick() {
        super.tick();
        updatePos();
    }

    private void updatePos() {
        if (player == null) return;
        Vec3d look  = player.getRotationVec(1.0f);
        Vec3d pos   = player.getPos().add(0, 1.1, 0).add(look);
        setPosition(pos);
        setYaw(player.headYaw);
        setPitch(player.getPitch());
    }

    public PlayerEntity getOwner() { return player; }
}
