package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client-side Meltdowner shield visual floating in front of the caster.
 * Original: EntityMdShield.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityMdShield extends LocalEntity {

    public static final float SIZE = 1.8f;

    /** Intrusive render state — updated each render frame. */
    public float rotation = 0f;

    private final PlayerEntity player;

    public EntityMdShield(EntityType<?> type, World world) {
        super(type, world);
        this.player = null;
    }

    public EntityMdShield(EntityType<?> type, PlayerEntity player) {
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
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d pos  = player.getPos().add(look).add(0, 1.1, 0);
        setPosition(pos);
        setYaw(player.headYaw);
        setPitch(player.getPitch());
    }

    public PlayerEntity getOwner() { return player; }
}
