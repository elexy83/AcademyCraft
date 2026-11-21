package cn.academy.ability.vanilla.hydrohand.entity;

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
 * A short visual effect of Hydro Hand (client only, never saved), spawned by HydroEffectsClient and drawn by
 * HydroFxRender.
 */
public class EntityHydroFx extends Entity implements IRenderPass {

    /** A serpent darting from the player to the target and back. */
    public static final int STRIKE = 0;
    /** Serpents flying from the player to a point (or back from it). */
    public static final int TRAVEL = 1;
    /** A splash: a ring and droplets. */
    public static final int SPLASH = 2;
    /** A rain drop pulled down to a point. */
    public static final int DROP = 3;
    /** Water spiralling out of the hand (summon) or back into it. */
    public static final int BURST = 4;
    /** The serpents falling apart. */
    public static final int FALL = 5;

    public int kind;
    public int life = 20, delay;
    public PlayerEntity player;
    public Entity target;
    public Vec3d from = Vec3d.ZERO, to = Vec3d.ZERO;
    public float size = 1;
    public int count = 1;
    public boolean back;
    public int seed;

    public EntityHydroFx(EntityType<? extends EntityHydroFx> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityHydroFx(World world, int kind) {
        this(ACEntities.HYDRO_FX, world);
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
                to = target.getPos().add(0, target.getHeight() * 0.6, 0);
                target = null;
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
