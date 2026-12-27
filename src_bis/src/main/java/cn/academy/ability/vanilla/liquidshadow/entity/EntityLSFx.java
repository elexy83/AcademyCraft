package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A short visual effect of Liquid Shadow (client only, never saved), spawned by LSEffectsClient, drawn by LSFxRender.
 */
public class EntityLSFx extends Entity implements IRenderPass {

    /**
     * Drops thrown out; liquid flying to an entity; a wave on the ground; a streak (to the sky, a spike); the puddle of
     * a melted clone; white streaks bursting out of a blow (a clone's javelin: Flash). (2 was the whip of a clone, now
     * its own arm: CloneRender.)
     */
    public static final int SPLASH = 0, TRAVEL = 1, RING = 3, STREAK = 4, PUDDLE = 5, BURST = 6;

    public int kind, life = 12;
    /** The flight of a streak (ticks); the rest of its life it stays planted, then melts. */
    public int flight;
    public Entity source, target;
    public Vec3d from = Vec3d.ZERO, to = Vec3d.ZERO;
    public float size = 1;
    public int seed;
    /** A burst: its streaks go from size to reach, width wide (as many as its flight). */
    public float reach, width;

    public EntityLSFx(EntityType<? extends EntityLSFx> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityLSFx(World world, int kind) {
        this(ACEntities.LS_FX, world);
        this.kind = kind;
    }

    public float progress(float partialTicks) {
        return Math.min(1, (age + partialTicks) / life);
    }

    @Override
    public void tick() {
        super.tick();
        if (target != null && target.isRemoved()) {
            to = target.getPos().add(0, target.getHeight() * 0.6, 0);
            target = null;
        }
        if (source != null && source.isRemoved()) {
            source = null;
        }
        if (age > life) {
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

    /** Rendered with the opaque things (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
