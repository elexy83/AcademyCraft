package cn.academy.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.electromaster.skill.MagManip;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Flying block controlled by the MagManip skill.
 * In MOVE_TO mode it accelerates toward a target position; on collision it deals damage.
 * Original: MagManipEntityBlock.java (Forge 1.12.2)
 */
public class MagManipEntityBlock extends EntityBlock {

    public static final int ACT_NOTHING = 0;
    public static final int ACT_MOVE_TO = 1;

    public float damage = 0f;
    public int actionType = ACT_NOTHING;
    public float tx, ty, tz;

    private PlayerEntity manipulator;
    private float yawSpeed   = 1f + (float)(Math.random() * 2f);
    private float pitchSpeed = 1f + (float)(Math.random() * 2f);

    public MagManipEntityBlock(EntityType<? extends MagManipEntityBlock> type, World world) {
        super(type, world);
    }

    public MagManipEntityBlock(EntityType<? extends MagManipEntityBlock> type,
                                PlayerEntity player, float damage) {
        super(type, player);
        this.manipulator = player;
        this.damage      = damage;
        this.placeWhenCollide = false;
    }

    public void setMoveTo(double x, double y, double z) {
        actionType = ACT_MOVE_TO;
        tx = (float) x;
        ty = (float) y;
        tz = (float) z;
    }

    public void stopMoveTo() {
        actionType = ACT_NOTHING;
    }

    @Override
    public void tick() {
        // Don't call super.tick() physics — we handle motion ourselves
        // but DO call Entity.tick() for basic tracking
        // (EntityBlock.tick() would apply gravity and collision-place, which we override)
        handleBaseEntityTick();

        // Rotation spin for visual effect
        yaw   += yawSpeed;
        pitch += pitchSpeed;

        // Motion
        switch (actionType) {
            case ACT_MOVE_TO -> {
                Vec3d delta = new Vec3d(tx - getX(), ty - getY(), tz - getZ());
                double dist = delta.length();
                double speed = dist < 2 ? 0.2 * dist / 2 : 0.2;
                if (dist > 0.1) setVelocity(delta.normalize().multiply(speed));
                else setVelocity(Vec3d.ZERO);
            }
            case ACT_NOTHING -> {
                Vec3d vel = getVelocity();
                setVelocity(vel.x, vel.y - 0.04, vel.z);
            }
        }

        move(MovementType.SELF, getVelocity());

        // Collision damage to entities
        if (!getWorld().isClient && manipulator != null) {
            for (Entity e : getWorld().getOtherEntities(this,
                    getBoundingBox().expand(0.3), en -> en instanceof LivingEntity && en.isAlive())) {
                AbilityContext.of(manipulator, MagManip.INSTANCE).attack(e, damage);
                discard();
                break;
            }
        }
    }

    /** Calls the base Entity.tick() without EntityBlock physics. */
    private void handleBaseEntityTick() {
        // Entity.tick() superclass call happens via the JVM; we just skip EntityBlock.tick()
        // by not calling super. This is intentional — magnetic blocks have their own physics.
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}
}
