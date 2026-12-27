package cn.academy.cyborg;

import cn.academy.entity.ACEntities;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** The cut that the blade of the Nitrogen Cutter leaves behind it (client only, never saved; drawn by WaterSlashRender). */
public class EntityWaterSlash extends Entity {

    /** In how many parts its crescent is cut; how long it stays once the blade has passed (ticks). */
    public static final int PARTS = 48, STAY = 8;

    public WaterSlash slash;
    /** The part of the cut where the blade stops (1: its end). */
    public float end = 1;
    /** How far the blade goes at each angle: the walls stop it. */
    public final float[] reach = new float[PARTS + 1];
    public int seed;

    public EntityWaterSlash(EntityType<? extends EntityWaterSlash> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityWaterSlash(World world, Entity by, WaterSlash slash, float end) {
        this(ACEntities.WATER_SLASH, world);
        this.slash = slash;
        this.end = end;
        seed = random.nextInt(10000);
        setPosition(slash.from());
        for (int i = 0; i <= PARTS; ++i) {
            BlockHitResult hit = touch(by, slash.toward(WaterSlash.angle(i / (double) PARTS)));
            reach[i] = (float) (hit.getType() == HitResult.Type.MISS ? WaterSlash.RANGE : Math.max(0.5, hit.getPos().distanceTo(slash.from())));
        }
    }

    private BlockHitResult touch(Entity by, Vec3d dir) {
        Vec3d to = slash.from().add(dir.multiply(WaterSlash.RANGE));
        return getWorld().raycast(new RaycastContext(slash.from(), to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, by));
    }

    /** How far the blade goes at a part of the cut. */
    public static float reach(float[] reach, float part) {
        float x = MathHelper.clamp(part, 0, 1) * (reach.length - 1);
        int i = Math.min(reach.length - 2, (int) x);
        return MathHelper.lerp(x - i, reach[i], reach[i + 1]);
    }

    @Override
    public void tick() {
        super.tick();
        if (slash == null || age > CyborgEffects.WATER_TURN + STAY) {
            discard();
            return;
        }
        float from = WaterSlash.ease((age - 1f) / CyborgEffects.WATER_TURN), to = Math.min(end, WaterSlash.ease(age / (float) CyborgEffects.WATER_TURN));
        for (int i = 0; i < 14 && to > from; ++i) {   // the nitrogen that splashes on the walls, along the blade: frost, vapor
            float part = MathHelper.lerp(random.nextFloat(), from, to), r = reach(reach, part);
            Vec3d d = slash.toward(WaterSlash.angle(part)), p = slash.from().add(d.multiply(r - 0.1));
            if (r < WaterSlash.RANGE - 0.05) {
                getWorld().addParticle(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, -d.x * 0.12 + spread(0.16), random.nextFloat() * 0.12, -d.z * 0.12 + spread(0.16));
                if (i % 4 == 0) {
                    BlockState s = getWorld().getBlockState(touch(this, d).getBlockPos());
                    getWorld().addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, -d.x * 0.06, random.nextFloat() * 0.05, -d.z * 0.06);
                    if (!s.isAir()) {
                        getWorld().addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, s), p.x, p.y, p.z, -d.x * 2, 1, -d.z * 2);
                    }
                }
            } else if (i % 3 == 0) {
                getWorld().addParticle(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, d.x * 0.08 + spread(0.08), 0.04, d.z * 0.08 + spread(0.08));
            }
        }
        if (age > 2) {   // then it falls
            for (int i = 0; i < 3; ++i) {
                float part = random.nextFloat() * end;
                Vec3d p = slash.from().add(slash.toward(WaterSlash.angle(part)).multiply(reach(reach, part) * (0.6 + 0.4 * random.nextFloat())));
                getWorld().addParticle(ParticleTypes.SNOWFLAKE, p.x, p.y - 0.1, p.z, 0, 0, 0);
            }
        }
    }

    private double spread(double x) {
        return (random.nextFloat() - 0.5) * x;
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

}
