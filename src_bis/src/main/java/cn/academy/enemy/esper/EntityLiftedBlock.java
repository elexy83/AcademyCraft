package cn.academy.enemy.esper;

import cn.academy.ability.vanilla.vecmanip.skill.IVecReflectable;
import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.entity.ACEntities;
import it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * A block lifted by a telekinetic rogue esper (not part of the original mod). Torn out of the ground around him, it rises
 * over his hand (or takes its place in the ring over his head for a volley, or in the shield that turns around him), then
 * flies at his target, tumbling.
 * <p>
 * A real block goes back into the world: it settles where it lands, like a falling block, or drops its item when it
 * shatters on someone. A copy (TelekinesisPower#find: the ground isn't natural, or mobGriefing is off) just crumbles.
 * A hit (a punch, an arrow) shatters it, held or thrown. Only the real ones are saved: loaded back, they fall down.
 */
public class EntityLiftedBlock extends ProjectileEntity implements IVecReflectable {

    /** Held over his hand, in the ring over his head, in the shield around him; thrown; falling back down. */
    public enum Mode {

        HAND, RING, SHIELD, THROWN, FALLING;

        public boolean isHeld() {
            return ordinal() <= SHIELD.ordinal();
        }

    }

    /** Half its size (blocks), what it loses on its way up each tick once thrown (blocks a tick). */
    public static final double HALF = 0.49, GRAVITY = 0.03;
    /** How long it flies at most (ticks): then it just falls. */
    private static final int MAX_FLIGHT = 60;

    private static final TrackedData<BlockState> BLOCK =
            DataTracker.registerData(EntityLiftedBlock.class, TrackedDataHandlerRegistry.BLOCK_STATE);
    private static final TrackedData<Byte> MODE = DataTracker.registerData(EntityLiftedBlock.class, TrackedDataHandlerRegistry.BYTE);
    /** Its place among the blocks lifted with it: index | count << 4. */
    private static final TrackedData<Byte> PLACE = DataTracker.registerData(EntityLiftedBlock.class, TrackedDataHandlerRegistry.BYTE);

    /** Torn out of the ground for real. */
    private boolean real;
    private float damage = 4, weight = 1;
    /** The ticks before the shield can hurt someone again. */
    private int contact;
    @Nullable
    private Mode lastMode;
    private int modeTicks;
    /** Where it comes from (its feet). */
    @Nullable
    private Vec3d origin;
    /** Just loaded from the save: nobody holds it any more. */
    private boolean loaded;

    // ---- Client: the last position and velocity sent by the server, how it is turned, the light of his power on it

    @Nullable
    private Vec3d serverPos, serverVelocity;
    public final Quaternionf turn = new Quaternionf(), prevTurn = new Quaternionf();
    public float aura, prevAura;

    public EntityLiftedBlock(EntityType<? extends EntityLiftedBlock> type, World world) {
        super(type, world);
    }

    /**
     * Server: the block at a place of the ground, lifted by holder, the index-th of count. real: the block was torn out
     * (the caller has removed it), otherwise a copy of it.
     */
    public EntityLiftedBlock(World world, EntityRogueEsper holder, BlockPos from, BlockState state, boolean real, Mode mode,
                             int index, int count) {
        this(ACEntities.LIFTED_BLOCK, world);
        setOwner(holder);
        this.real = real;
        float h = state.getHardness(world, from);
        weight = h < 0 ? 3 : MathHelper.clamp(h, 0.5f, 3);
        dataTracker.set(BLOCK, state);
        dataTracker.set(MODE, (byte) mode.ordinal());
        dataTracker.set(PLACE, (byte) (index | count << 4));
        setPosition(from.getX() + 0.5, from.getY() + 0.01, from.getZ() + 0.5);
        resetPosition();
        origin = getPos();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(BLOCK, Blocks.AIR.getDefaultState());
        builder.add(MODE, (byte) Mode.FALLING.ordinal());
        builder.add(PLACE, (byte) (1 << 4));
    }

    // ---- What it is

    public BlockState getBlock() {
        return dataTracker.get(BLOCK);
    }

    public Mode getMode() {
        return Mode.values()[MathHelper.clamp(dataTracker.get(MODE), 0, Mode.values().length - 1)];
    }

    private void setMode(Mode m) {
        dataTracker.set(MODE, (byte) m.ordinal());
    }

    public int getIndex() {
        return dataTracker.get(PLACE) & 15;
    }

    private int getCount() {
        return Math.max(1, dataTracker.get(PLACE) >> 4 & 15);
    }

    /** How much it hurts: its hardness, from 0.5 (dirt, sand) to 3 (deepslate). */
    public float getWeight() {
        return weight;
    }

    /** The telekinetic who lifted it (null on a client that doesn't see him, or once it was sent back). */
    @Nullable
    private EntityRogueEsper getHolder() {
        return getOwner() instanceof EntityRogueEsper e ? e : null;
    }

    public Vec3d center() {
        return getPos().add(0, HALF, 0);
    }

    private void setCenter(Vec3d c) {
        setPosition(c.x, c.y - HALF, c.z);
    }

    // ---- Life

    @Override
    public void tick() {
        super.tick();
        boolean client = getWorld().isClient;
        if (loaded && !client) {
            loaded = false;
            letGo();
            return;
        }
        Mode m = getMode();
        if (m != lastMode) {
            lastMode = m;
            modeTicks = 0;
        } else {
            ++modeTicks;
        }
        if (m.isHeld()) {
            held(m);
        } else if (m == Mode.THROWN) {
            fly();
        } else {
            fall();
        }
        if (client) {
            clientTick(m);
        }
    }

    /** Held by his power: both sides put it in its place around him. */
    private void held(Mode m) {
        boolean client = getWorld().isClient;
        EntityRogueEsper h = getHolder();
        if (!client && (h == null || !h.isAlive() || m != Mode.SHIELD && !TelekinesisPower.holdsBlocks(h.getAction()))) {
            letGo();   // he died, was interrupted, or has nobody left to throw it at
            return;
        }
        if (h == null) {
            return;   // this client doesn't see him: it follows the server
        }
        setVelocity(Vec3d.ZERO);
        setCenter(heldAt(h, m));
        if (!client && m == Mode.SHIELD) {
            shield(h);
        }
    }

    /** Where its center is while he holds it: out of the ground (shaking), straight up, then toward its place. */
    private Vec3d heldAt(EntityRogueEsper h, Mode m) {
        int i = getIndex();
        float t = age + i * TelekinesisPower.LIFT_STEP;   // lifted one after the other: the same clock for all
        double a = h.getId() + i * Math.PI * 2 / getCount();
        Vec3d to = switch (m) {
            case RING -> around(h, a + t * 0.08, 1.5, 3.1 + 0.1 * MathHelper.sin(t * 0.21f + i * 1.7f));
            case SHIELD -> around(h, a + t * 0.2, 1.55, 1.0 + 0.2 * MathHelper.sin(t * 0.17f + i * 2.1f));
            default -> h.bodyPoint(0.5, 2.8, 0.3).add(0, 0.05 * MathHelper.sin(t * 0.3f), 0);
        };
        float k = MathHelper.clamp(age / (float) TelekinesisPower.riseTime(h, m), 0, 1);
        if (k >= 1 || origin == null) {
            return to;
        }
        Vec3d from = origin.add(0, HALF, 0);
        float up = smooth(k), side = smooth((k - 0.3f) / 0.7f);
        double shake = 0.06 * Math.max(0, 1 - k / 0.4);
        return new Vec3d(MathHelper.lerp(side, from.x, to.x) + shake * MathHelper.sin(age * 2.7f),
                MathHelper.lerp(up, from.y, to.y),
                MathHelper.lerp(side, from.z, to.z) + shake * MathHelper.cos(age * 3.4f));
    }

    private static Vec3d around(EntityRogueEsper h, double angle, double radius, double y) {
        double s = h.getScale();
        return h.getPos().add(Math.cos(angle) * radius * s, y * s, Math.sin(angle) * radius * s);
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /**
     * Server, turning around him: it knocks back those who come too close (the projectiles and the punches just hit it
     * instead of him). When the shield's time is over, it flies at his target.
     */
    private void shield(EntityRogueEsper h) {
        if (contact > 0) {
            --contact;
        } else if (age > 10) {
            for (LivingEntity le : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(0.15),
                    this::canHit)) {
                le.damage(source(), TelekinesisPower.SHIELD_DAMAGE);
                contact = 10;
                break;
            }
        }
        if (age > TelekinesisPower.SHIELD_TIME + getIndex() * 6) {
            LivingEntity t = h.getTarget();
            if (t != null && t.isAlive() && h.canSee(t)) {
                TelekinesisPower.throwAt(h, this, t);
            } else {
                letGo();
            }
        }
    }

    /** Server: thrown from a point (its center) with a velocity (blocks a tick); damage: what it does to whom it hits. */
    public void launch(Vec3d from, Vec3d velocity, float damage) {
        this.damage = damage;
        setCenter(from);
        setVelocity(velocity);
        velocityDirty = true;
        setMode(Mode.THROWN);
    }

    private void fly() {
        World w = getWorld();
        Vec3d v = getVelocity(), c = center();
        double len = v.length();
        if (len > 1e-6) {
            Vec3d dir = v.multiply(1 / len), ahead = dir.multiply(HALF * 0.9);   // its front face, not its center, hits
            BlockHitResult wall = w.raycast(new RaycastContext(c, c.add(v).add(ahead), RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, this));
            boolean stopped = wall.getType() != HitResult.Type.MISS;
            Vec3d end = stopped ? wall.getPos().subtract(ahead) : c.add(v);
            if (!w.isClient) {
                EntityHitResult who = ProjectileUtil.getEntityCollision(w, this, c, end,
                        getBoundingBox().stretch(v).expand(1), this::canHit, (float) HALF * 0.9f);
                if (who == null) {   // it doesn't find someone whom the block is already in (thrown at close range)
                    List<Entity> in = w.getOtherEntities(this, getBoundingBox(), this::canHit);
                    who = in.isEmpty() ? null : new EntityHitResult(in.get(0));
                }
                if (who != null) {
                    hitOrDeflect(who);
                    if (isRemoved() || !getVelocity().equals(v)) {
                        return;   // shattered, or turned away (a breeze): it goes on from there
                    }
                }
            }
            if (stopped) {
                setCenter(end);
                if (w.isClient) {
                    setVelocity(Vec3d.ZERO);   // the server tells what becomes of it
                } else {
                    hitOrDeflect(wall);
                }
                return;
            }
        }
        setPosition(getPos().add(v));
        setVelocity(v.x, v.y - GRAVITY, v.z);
        if (!w.isClient && modeTicks > MAX_FLIGHT) {
            letGo();
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (hit.getEntity().damage(source(), damage) && hit.getEntity() instanceof LivingEntity le) {
            Vec3d v = getVelocity();
            le.takeKnockback(0.2 + 0.15 * weight, -v.x, -v.z);   // the harder, the heavier
            le.velocityModified = true;
        }
        shatter();
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (!real) {
            shatter();
            return;
        }
        if (getWorld() instanceof ServerWorld w) {
            Vec3d p = hit.getPos();
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, getBlock()), p.x, p.y, p.z, 22, 0.25, 0.25, 0.25,
                    0.12);
            BlockSoundGroup g = getBlock().getSoundGroup();
            sound(g.getPlaceSound(), g.getVolume() * 1.3f, g.getPitch() * 0.65f);
        }
        if (!fallInto(hit.getBlockPos().offset(hit.getSide())) && !fallInto(BlockPos.ofFloored(center()))) {
            shatter();
        }
    }

    /** Server: nobody holds it any more. A real block falls straight down and settles there, a copy crumbles. */
    public void letGo() {
        if (getWorld().isClient || isRemoved()) {
            return;
        }
        BlockPos p = BlockPos.ofFloored(center());
        if (!real || !fallInto(p) && !fallInto(p.up())) {
            shatter();
        }
    }

    /** Makes it fall straight down a column from this position; false if there is something in it. */
    private boolean fallInto(BlockPos p) {
        World w = getWorld();
        if (!w.getBlockState(p).getCollisionShape(w, p).isEmpty()) {
            return false;
        }
        setPosition(p.getX() + 0.5, Math.max(getY(), p.getY()), p.getZ() + 0.5);
        setVelocity(Vec3d.ZERO);
        velocityDirty = true;
        setMode(Mode.FALLING);
        return true;
    }

    private void fall() {
        setVelocity(0, getVelocity().y * 0.98 - 0.04, 0);
        move(MovementType.SELF, getVelocity());
        if (getWorld().isClient) {
            return;
        }
        if (isOnGround()) {
            settle();
        } else if (modeTicks > 600 || getY() < getWorld().getBottomY() - 8) {
            shatter();
        }
    }

    /** It becomes a block of the world again where it landed; it breaks if there is no room for it. */
    private void settle() {
        World w = getWorld();
        BlockPos p = BlockPos.ofFloored(getX(), getY() + 0.01, getZ());
        BlockState s = Block.postProcessState(getBlock(), w, p);   // fitted to what is around it there
        if (real && !s.isAir() && w.getBlockState(p).isReplaceable() && s.canPlaceAt(w, p) &&
                !FallingBlock.canFallThrough(w.getBlockState(p.down())) && w.canPlace(s, p, ShapeContext.absent()) &&
                w.setBlockState(p, s, Block.NOTIFY_ALL)) {
            BlockSoundGroup g = s.getSoundGroup();
            sound(g.getPlaceSound(), (g.getVolume() + 1) / 2, g.getPitch() * 0.8f);
            w.emitGameEvent(GameEvent.BLOCK_PLACE, p, GameEvent.Emitter.of(getOwner(), s));
            discard();
        } else {
            shatter();
        }
    }

    /** It bursts into pieces; a real block drops what it drops when it is mined. */
    private void shatter() {
        if (isRemoved() || !(getWorld() instanceof ServerWorld w)) {
            return;
        }
        Vec3d c = center();
        BlockState s = getBlock();
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, s), c.x, c.y, c.z, 50, 0.3, 0.3, 0.3, 0.18);
        w.spawnParticles(GunhaParticles.spark(TelekinesisPower.MOTE, 0.08f), c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.08);
        BlockSoundGroup g = s.getSoundGroup();
        sound(g.getBreakSound(), (g.getVolume() + 1) / 2 * 1.2f, g.getPitch() * 0.75f);
        if (real) {
            Block.dropStacks(s, w, BlockPos.ofFloored(c));
        }
        discard();
    }

    private void sound(SoundEvent s, float volume, float pitch) {
        getWorld().playSound(null, getX(), getY() + HALF, getZ(), s, SoundCategory.HOSTILE, volume, pitch);
    }

    // ---- Hits

    private DamageSource source() {
        return getDamageSources().create(TelekinesisPower.DAMAGE, this, getOwner());
    }

    /** Not his gang, nor what it throws (the other blocks, the fireballs of a pyrokinetic). */
    @Override
    protected boolean canHit(Entity e) {
        return super.canHit(e) && !e.noClip && !EntityRogueEsper.allies(this, e) &&
                !(e instanceof ProjectileEntity p && EntityRogueEsper.allies(this, p.getOwner()));
    }

    /** It can be struck (the crosshair finds it, an arrow stops on it). */
    @Override
    public boolean canHit() {
        return !isRemoved() && getMode() != Mode.FALLING;
    }

    @Override
    public float getTargetingMargin() {
        return getMode() == Mode.THROWN ? 0.4f : 0.05f;
    }

    /** Struck (a punch, an arrow, an explosion): it shatters. */
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || getMode() == Mode.FALLING || EntityRogueEsper.allies(source.getAttacker(), this)) {
            return false;
        }
        shatter();
        return true;
    }

    /** A block of the shield throws back away from him, whichever way it turns. */
    @Override
    public DoubleDoubleImmutablePair getKnockback(LivingEntity target, DamageSource source) {
        Entity o = getOwner();
        return getMode() == Mode.SHIELD && o != null
                ? DoubleDoubleImmutablePair.of(target.getX() - o.getX(), target.getZ() - o.getZ())
                : super.getKnockback(target, source);
    }

    // ---- Vector Manipulation

    /** Sent back: it is the reflecting player's, and can hit the gang. */
    @Override
    public void onVecReflected(PlayerEntity by) {
        setOwner(by);
        velocityDirty = true;
    }

    /** Stopped: it just falls. */
    @Override
    public void onVecStopped(PlayerEntity by) {
        letGo();
    }

    @Override
    public boolean isVecFlying() {
        return getMode() == Mode.THROWN;
    }

    // ---- Client

    private void clientTick(Mode m) {
        prevTurn.set(turn);
        prevAura = aura;
        aura += ((m.isHeld() ? 1 : m == Mode.THROWN ? 0.6f : 0) - aura) * 0.25f;
        float out = MathHelper.clamp((age - 4) / 10f, 0, 1);   // it doesn't turn while it is still in the ground
        switch (m) {
            case HAND, RING -> turnAbout(0.07f * out, 0.3f, 1, 0.2f);
            case SHIELD -> turnAbout(0.17f * out, 0.2f, 1, -0.35f);
            case THROWN -> {   // tumbling forward
                Vec3d v = getVelocity();
                turnAbout(0.38f, (float) v.z, 0, (float) -v.x);
            }
            default -> {   // upright again, as it will settle
                Vector3f f = turn.transform(new Vector3f(0, 0, 1));
                float quarter = MathHelper.HALF_PI;
                turn.slerp(new Quaternionf().rotationY(Math.round(MathHelper.atan2(f.x, f.z) / quarter) * quarter), 0.4f);
            }
        }
        BlockState s = getBlock();
        if (s.isAir() || m == Mode.FALLING) {
            return;
        }
        World w = getWorld();
        Random r = random;
        BlockStateParticleEffect crumb = new BlockStateParticleEffect(ParticleTypes.BLOCK, s);
        Vec3d c = center(), v = getVelocity();
        int crumbs = m == Mode.THROWN ? 2 : age < 12 ? 3 : r.nextInt(5) == 0 ? 1 : 0;   // it loses earth as it comes out
        for (int i = 0; i < crumbs; ++i) {
            w.addParticle(crumb, c.x + (r.nextDouble() - 0.5) * 0.9 - v.x * 0.6, c.y - 0.4 - v.y * 0.6,
                    c.z + (r.nextDouble() - 0.5) * 0.9 - v.z * 0.6, 0, -0.05, 0);
        }
        if (r.nextInt(m == Mode.THROWN ? 1 : 3) == 0) {   // the motes of his power around it
            Vec3d o = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().multiply(0.78);
            w.addParticle(GunhaParticles.spark(TelekinesisPower.MOTE, 0.05f), c.x + o.x - v.x * 0.5, c.y + o.y - v.y * 0.5,
                    c.z + o.z - v.z * 0.5, -o.z * 0.04, 0.02, o.x * 0.04);
        }
    }

    /** Turns it by an angle (radians) about an axis of the world. */
    private void turnAbout(float angle, float x, float y, float z) {
        if (x * x + y * y + z * z > 1e-6f) {
            new Quaternionf().rotationAxis(angle, new Vector3f(x, y, z).normalize()).mul(turn, turn);
        }
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (MODE.equals(data) && getWorld().isClient) {
            Mode m = getMode();
            // the client held it by itself: what the server has just sent (its place, its velocity) applies now
            if (!m.isHeld() && serverPos != null) {
                setPosition(serverPos);
            }
            if (m == Mode.THROWN && serverVelocity != null) {
                setVelocity(serverVelocity);
            } else if (m == Mode.FALLING) {
                setVelocity(Vec3d.ZERO);
            }
        }
    }

    @Override
    public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int steps) {
        serverPos = new Vec3d(x, y, z);
        if (!getMode().isHeld() || getHolder() == null) {
            setPosition(x, y, z);
        }
    }

    @Override
    public void setVelocityClient(double x, double y, double z) {
        serverVelocity = new Vec3d(x, y, z);
        setVelocity(serverVelocity);
    }

    @Override
    public void onSpawnPacket(EntitySpawnS2CPacket packet) {
        super.onSpawnPacket(packet);
        origin = getPos();
        serverVelocity = new Vec3d(packet.getVelocityX(), packet.getVelocityY(), packet.getVelocityZ());
        setVelocity(serverVelocity);
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 128 * 128;
    }

    // ---- The rest of an entity

    @Override
    protected MoveEffect getMoveEffect() {
        return MoveEffect.NONE;
    }

    @Override
    public boolean doesRenderOnFire() {
        return false;
    }

    /** A copy isn't saved; a real block is, or the ground would keep its hole. */
    @Override
    public boolean shouldSave() {
        return real && super.shouldSave();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.put("Block", NbtHelper.fromBlockState(getBlock()));
        nbt.putBoolean("Real", real);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(BLOCK, NbtHelper.toBlockState(getWorld().createCommandRegistryWrapper(RegistryKeys.BLOCK),
                nbt.getCompound("Block")));
        real = nbt.getBoolean("Real");
        loaded = true;
    }

}
