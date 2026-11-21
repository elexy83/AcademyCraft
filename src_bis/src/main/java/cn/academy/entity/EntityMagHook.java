package cn.academy.entity;

import cn.academy.ACItems;
import cn.academy.Resources;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.MotionHandler;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeathFolD
 * <p>
 * 1.21: setSize of 1.12 is the dimensions the entity reports ({@link #getDimensions}).
 */
public class EntityMagHook extends EntityAdvanced
{

    private static final TrackedData<Boolean> IS_HIT = DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Direction> HIT_SIDE = DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.FACING);
    private static final TrackedData<Integer> HOOK_X = DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> HOOK_Y = DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> HOOK_Z = DataTracker.registerData(EntityMagHook.class, TrackedDataHandlerRegistry.INTEGER);

    /** setSize(1f, 1f) of realSetStill (the type's dimensions are setSize(.5f, .5f)) */
    private boolean stillSize;

    {
        Rigidbody rb = new Rigidbody();
        rb.gravity = 0.05;
        addMotionHandler(rb);
        // setSize(.5f, .5f): dimensions of the entity type
    }

    public boolean isHit;
    public Direction hitSide = Direction.DOWN;
    public int hookX, hookY, hookZ;

    boolean doesSetStill;

    public EntityMagHook(final PlayerEntity player) {
        super(ACEntities.MAG_HOOK, player.getWorld());
        // player.eyeHeight of 1.12: the standing eye height
        setPosition(player.getX(), player.getY() + player.getEyeHeight(EntityPose.STANDING), player.getZ());
        Vec3d look = player.getRotationVector();
        setVelocity(look.x * 2, look.y * 2, look.z * 2);

        setRotation(player.getYaw(), player.getPitch());

        Rigidbody rb = this.getMotionHandler(Rigidbody.class);
        rb.entitySel = EntitySelectors.exclude(player);

        this.regEventHandler(new CollideEvent.CollideHandler() {

            @Override
            public void onEvent(CollideEvent event) {
                RayTraceResult res = event.result;
                if(res.typeOfHit == RayTraceResult.Type.ENTITY) {
                    if(!(res.entityHit instanceof EntityMagHook) || ((EntityMagHook)res.entityHit).isHit) {
                        if(!(res.entityHit instanceof EntityMagHook))
                            res.entityHit.damage(getWorld().getDamageSources().playerAttack(player), 4);
                        dropAsItem();
                    }
                } else {
                    isHit = true;
                    hitSide = res.sideHit;
                    hookX = res.getBlockPos().getX();
                    hookY = res.getBlockPos().getY();
                    hookZ = res.getBlockPos().getZ();
                    setStill();
                }
            }

        });
        this.velocityDirty = true; // isAirBorne
        this.setOnGround(false);
    }

    public EntityMagHook(EntityType<? extends EntityMagHook> type, World world) {
        super(type, world);
        this.velocityDirty = true; // isAirBorne
        this.setOnGround(false);
        this.ignoreCameraFrustum = true;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(HIT_SIDE, Direction.DOWN);
        builder.add(IS_HIT, false);
        builder.add(HOOK_X, 0);
        builder.add(HOOK_Y, 0);
        builder.add(HOOK_Z, 0);
    }

    @Override
    public void tick() {
        if(this.doesSetStill) {
            doesSetStill = false;
            realSetStill();
        }
        super.tick();
        sync();
    }

    @Override
    public void onPlayerCollision(PlayerEntity par1EntityPlayer) {
//        if(!world.isRemote && ticksExisted > 20)
//            this.dropAsItem();
    }

    private void sync() {
        if(getWorld().isClient) {
            boolean lastHit = isHit;

            hitSide = dataTracker.get(HIT_SIDE);
            isHit = dataTracker.get(IS_HIT);

            hookX = dataTracker.get(HOOK_X);
            hookY = dataTracker.get(HOOK_Y);
            hookZ = dataTracker.get(HOOK_Z);
            if(!lastHit && isHit) {
                setStill();
            }
        } else {
            dataTracker.set(HIT_SIDE, hitSide);
            dataTracker.set(IS_HIT, isHit);

            dataTracker.set(HOOK_X, hookX);
            dataTracker.set(HOOK_Y, hookY);
            dataTracker.set(HOOK_Z, hookZ);
        }
    }

    /** attackEntityFrom of 1.12 */
    @Override
    public boolean damage(DamageSource ds, float dmg) {
        if(isHit && !getWorld().isClient && ds.getAttacker() instanceof PlayerEntity) {
            dropAsItem();
        }
        return true;
    }

    /** canBeCollidedWith of 1.12 */
    @Override
    public boolean canHit() {
        return this.isHit;
    }

    private void dropAsItem() {
        getWorld().spawnEntity(new ItemEntity(getWorld(), getX(), getY(), getZ(), new ItemStack(ACItems.mag_hook)));
        discard();
    }

    private void setStill() {
        this.doesSetStill = true;
    }

    private void realSetStill() {
        setVelocity(0, 0, 0);
        if(getWorld() != null) {
            this.playSound(Resources.sound("maghook_land"), .8f, 1.0f);
        }
        this.stillSize = true; // setSize(1f, 1f)
        this.calculateDimensions();
        this.removeMotionHandlers();
        this.addMotionHandler(new MotionHandler() {

            @Override
            public void onStart() {}

            @Override
            public void onUpdate() {
                preRender();
                if(!getWorld().isClient) {
                    //Check block consistency
                    if(getWorld().isAir(new BlockPos(hookX, hookY, hookZ))) {
                        dropAsItem();
                    }
                }
            }

            @Override
            public String getID() {
                return "huh";
            }

        });


    }

    @Override
    public EntityDimensions getDimensions(EntityPose pose) {
        return stillSize ? EntityDimensions.changing(1f, 1f) : super.getDimensions(pose);
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {
        tag.putBoolean("isHit", isHit);
        tag.putInt("hitSide", hitSide.getId());
        tag.putInt("hookX", hookX);
        tag.putInt("hookY", hookY);
        tag.putInt("hookZ", hookZ);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        isHit = tag.getBoolean("isHit");
        hitSide = Direction.byId(tag.getInt("hitSide"));
        hookX = tag.getInt("hookX");
        hookY = tag.getInt("hookY");
        hookZ = tag.getInt("hookZ");

        if(isHit) {
            setStill();
        }
    }

    public void preRender() {
        if(this.isHit) {
            switch(hitSide.getId()) {
            case 0:
                setPitch(-90); break;
            case 1:
                setPitch(90); break;
            case 2:
                setYaw(0); setPitch(0); break;
            case 3:
                setYaw(180); setPitch(0); break;
            case 4:
                setYaw(-90); setPitch(0); break;
            case 5:
                setYaw(90); setPitch(0); break;
            }
//            EnumFacing fd = EnumFacing.getFront(hitSide);
            setPosition(hookX + 0.5 + hitSide.getOffsetX() * 0.51,
                    hookY + 0.5 + hitSide.getOffsetY() * 0.51,
                    hookZ + 0.5 + hitSide.getOffsetZ() * 0.51);
        }
    }

}
