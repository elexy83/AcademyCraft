package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A Hydro Hand effect in the world, not held by a player's currents (client only, never saved; drawn by
 * HydroFxRender): a hit of water, the ball bursting, a needle of the rain.
 */
public class EntityHydroFx extends Entity implements IRenderPass {

    /** The chosen hit (2D): skirt, white ring, swirls, drops. */
    public static final int BURST = 0;
    /** Hydro Sphere's ball bursting: a big hit, drops, the ground wet under it. */
    public static final int BALL = 1;
    /** Rain Barrage: a falling drop stops, turns to its target and flies into it as a needle, then its small hit. */
    public static final int NEEDLE = 2;

    public int kind;
    /** The client time it starts, and how long it lasts (seconds). */
    public double t0, duration = 1.3;
    /** Where it hits (BURST, BALL: the entity's place), along what; NEEDLE: where it forms, into what. */
    public Vec3d at = Vec3d.ZERO, axis = new Vec3d(0, 0, -1), from = Vec3d.ZERO, into = new Vec3d(0, 0, -1);
    public float scale = 1, life = 0.5f;
    public int swirls = 6, drops = 14, seed;
    /** The ground under it (world y), where its drops end. */
    public double floor;

    public EntityHydroFx(EntityType<? extends EntityHydroFx> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityHydroFx(World world, int kind) {
        this(ACEntities.HYDRO_FX, world);
        this.kind = kind;
        t0 = GameTimer.getTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (GameTimer.getTime() - t0 > duration) {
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
    public boolean shouldSave() {
        return false;
    }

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
