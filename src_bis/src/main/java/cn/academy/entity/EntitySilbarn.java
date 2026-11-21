package cn.academy.entity;

import cn.academy.Resources;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.particle.ParticleFactory;
import cn.lambdalib2.particle.decorators.ParticleDecorator;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.render.obj.ObjLegacyRender;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.EntityCallback;
import cn.lambdalib2.util.entityx.MotionHandler;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeathFolD
 * <p>
 * 1.21: readEntityFromNBT of 1.12 killed the silbarn: it is discarded on its first tick (see {@link #readCustomDataFromNbt}).
 */
public class EntitySilbarn extends EntityAdvanced
{
    private static final TrackedData<Byte> HIT_SYNC = DataTracker.registerData(EntitySilbarn.class, TrackedDataHandlerRegistry.BYTE);


    /* @SideOnly(Side.CLIENT) */
    static ParticleFactory particles;

    /** @StateEventCallback init(FMLInitializationEvent), client */
    public static void init() {
        Particle p = new Particle((World) null);
        p.texture = Resources.getTexture("entities/silbarn_frag");
        p.size = 0.1f;
        p.gravity = 0.03f;
        p.customRotation = true;

        particles = new ParticleFactory(p);
        particles.addDecorator(new ParticleDecorator() {

            double vx, vy;
            final double fac = 25;
            {
                double phi = RandUtils.nextDouble() * Math.PI * 2;
                vx = Math.sin(phi);
                vy = Math.cos(phi);
            }

            @Override
            public void decorate(Particle particle) {
                particle.addMotionHandler(new MotionHandler() {
                    @Override
                    public String getID() { return "Rotator"; }
                    @Override
                    public void onStart() {
                        particle.setYaw(RandUtils.nextFloat() * 360);
                        particle.setPitch(RandUtils.rangef(-90, 90));
                    }

                    @Override
                    public void onUpdate() {
                        particle.setYaw((float) (particle.getYaw() + vx * fac));
                        particle.setPitch((float) (particle.getPitch() + vy * fac));
                    }
                });
            }

        });
    }

    boolean hit;

    double createTime;

    Vec3d axis = new Vec3d(random.nextInt(), random.nextInt(), random.nextInt());

    /** The original's readEntityFromNBT killed the silbarn */
    private boolean loadedFromNbt;

    {
        final Rigidbody rigidbody = new Rigidbody();
        rigidbody.linearDrag = 0.8;
        rigidbody.entitySel = EntitySelectors.nothing();

        this.addMotionHandler(rigidbody);
        //this.addDaemonHandler(new GravityApply(this, 0.05));
        executeAfter((EntityCallback<EntitySilbarn>) ent -> rigidbody.gravity = 0.12, 50);
        // setSize(.4f, .4f): dimensions of the entity type
    }

    public EntitySilbarn(PlayerEntity player) {
        super(ACEntities.SILBARN, player.getWorld());
        this.regEventHandler(new CollideEvent.CollideHandler() {

            @Override
            public void onEvent(CollideEvent event) {
                if(!hit) {
                    hit = true;
                    if(event.result.entityHit instanceof EntitySilbarn)
                        playSound(Resources.sound("entity.silbarn_heavy"), 0.5f, 1.0f);
                    else
                        playSound(Resources.sound("entity.silbarn_light"), 0.5f, 1.0f);
                    executeAfter((EntityCallback<EntitySilbarn>) Entity::discard, 10);
                }
            }

        });

        // player.eyeHeight of 1.12: the standing eye height
        setPosition(player.getX(), player.getY() + player.getEyeHeight(EntityPose.STANDING), player.getZ());

        Vec3d look = player.getRotationVector();
        setVelocity(look.x, look.y, look.z);

        this.setYaw(player.getHeadYaw());
        this.velocityDirty = true; // isAirBorne
        this.setOnGround(false);
    }

    public EntitySilbarn(EntityType<? extends EntitySilbarn> type, World world) {
        super(type, world);
        if(world != null && world.isClient)
        {
            this.createTime = GameTimer.getTime();

            this.regEventHandler(new CollideEvent.CollideHandler() {
                @Override
                public void onEvent(CollideEvent event) {
                    if(!hit) {
                        RayTraceResult res = event.result;
                        Direction dir = res.sideHit;
                        final double mul = 0.1;
                        double tx = res.hitVec.x + dir.getOffsetY() * mul,
                                ty = res.hitVec.y + dir.getOffsetY() * mul,
                                tz = res.hitVec.z + dir.getOffsetZ() * mul;
                        spawnEffects(tx, ty, tz);
                        discard();
                    }
                    hit = true;
                }
            });
        }


        this.velocityDirty = true; // isAirBorne
        this.setOnGround(false);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(HIT_SYNC, (byte) 0);
    }

    public boolean isHit() {
        return hit;
    }

    @Override
    public void tick() {
        if (loadedFromNbt) {
            discard();
            return;
        }
        super.tick();
        sync();
    }

    private void sync() {
        if(getWorld().isClient) {
            boolean b = dataTracker.get(HIT_SYNC) != 0;
            if(!hit && b) {
                spawnEffects(getX(), getY(), getZ());
            }
            hit = b;
        } else {
            dataTracker.set(HIT_SYNC, (byte) (hit ? 1 : 0));
        }
    }

    /** canBeCollidedWith of 1.12 */
    @Override
    public boolean canHit() {
        return true;
    }

    /* @SideOnly(Side.CLIENT) (the position it is given isn't used: the fragments start at the silbarn) */
    private void spawnEffects(double tx, double ty, double tz) {
        int n = RandUtils.rangei(18, 27);
        for(int i = 0; i < n; ++i) {
            double vel = RandUtils.ranged(0.08, 0.18),
                vsq = vel * vel,
                vx = random.nextDouble() * vel,
                vxsq = vx * vx,
                vy = random.nextDouble() * Math.sqrt(vsq - vxsq),
                vz = Math.sqrt(vsq - vxsq - vy * vy);
            vx *= random.nextBoolean() ? 1 : -1;
            vy *= random.nextBoolean() ? 1 : -1;
            vz *= random.nextBoolean() ? 1 : -1;
            vy += 0.2;

            particles.setPosition(getX(), getY(), getZ());
            particles.setVelocity(vx, vy, vz);
            getWorld().spawnEntity(particles.next(getWorld()));
        }
        //TileMatrix
    }

    /* @SideOnly(Side.CLIENT) @RegEntityRender(EntitySilbarn.class) */
    public static class RenderSibarn extends LegacyEntityRender<EntitySilbarn> {

        private final ObjLegacyRender model = Resources.getModel("silbarn");
        private final Identifier tex = Resources.getTexture("models/silbarn");

        public RenderSibarn(EntityRendererFactory.Context ctx) {
            super(ctx);
        }

        @Override
        public void doRender(EntitySilbarn var1, double x, double y,
                double z, float var8, float var9) {
            EntitySilbarn sibarn = var1;
            if(sibarn.hit)
                return;
            GL11.glPushMatrix();
            GL11.glTranslated(x, y, z);
            RenderUtils.loadTexture(tex);
            double scale = .05;
            GL11.glScaled(scale, scale, scale);
            GL11.glRotated(0.03 * (long)((GameTimer.getTime() - sibarn.createTime) * 1000),
                    sibarn.axis.x, sibarn.axis.y, sibarn.axis.z);
            GL11.glRotated(-var1.getYaw(), 0, 1, 0);
            GL11.glRotated(90, 1, 0, 0);
            model.renderAll();
            GL11.glPopMatrix();
        }

    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        loadedFromNbt = true; // setDead()
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

}
