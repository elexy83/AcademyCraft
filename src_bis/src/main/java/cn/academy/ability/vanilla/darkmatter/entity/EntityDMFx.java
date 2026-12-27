package cn.academy.ability.vanilla.darkmatter.entity;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A short visual effect of Dark Matter (client only, never saved), spawned by DMEffectsClient and drawn by DMFxRender.
 */
public class EntityDMFx extends Entity implements IRenderPass {

    public static final int GALE = 1, EXPLOSION = 3, SPARKLE = 4, CONVERGE = 5, CUT = 6, LANCE_HIT = 7, PRISM_HIT = 8;

    public int kind;
    public int life = 20, delay;
    public PlayerEntity player;
    /** The player's look and body yaw when the effect was spawned. */
    public Vec3d look = new Vec3d(0, 0, 1);
    public float yaw;
    public Vec3d at = Vec3d.ZERO, to = Vec3d.ZERO;
    public float size = 1;
    public int seed;
    /** What the effect is on (a cut, the prism's light): it moves with it; null if none. */
    public Entity target;

    public EntityDMFx(EntityType<? extends EntityDMFx> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityDMFx(World world, int kind) {
        this(ACEntities.DM_FX, world);
        this.kind = kind;
    }

    /** Progress in [0, 1] (negative before the delay). */
    public float progress(float partialTicks) {
        return Math.min(1, (age + partialTicks - delay) / life);
    }

    @Override
    public void tick() {
        super.tick();
        if (player != null && player.isRemoved()) {
            player = null;
        }
        if (target != null) {
            if (target.isRemoved()) {
                target = null;
            } else {
                setPosition(target.getPos());
            }
        }
        if (age > delay + life) {
            discard();
        }
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public boolean shouldRender(double distance) {
        return distance < 96 * 96;
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
