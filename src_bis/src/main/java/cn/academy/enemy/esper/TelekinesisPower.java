package cn.academy.enemy.esper;

import cn.academy.AcademyCraft;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.enemy.sogiita.GunhaParticles;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Telekinesis, the second power of the rogue espers (the user's choice: a gangster who lifts the blocks around him and
 * throws them; after Kirifu Megumi and the block throwing espers of the wiki). Level 2: one block at a time, a push that
 * throws back those who come close. Level 3 (the gang leaders): faster and stronger, plus a volley of four blocks, a
 * shield of blocks turning around him, and a grip that lifts his target and slams it down.
 * <p>
 * The blocks are torn out of natural ground for real (the tag telekinesis_liftable, the gamerule mobGriefing), copied
 * from any other floor. Hurt while he concentrates, he drops everything. Spec: ROGUE_ESPER.md.
 */
public final class TelekinesisPower extends EsperPower {

    public static final int LIFT = 1, THROW = 2, PUSH = 3, RAISE = 4, VOLLEY = 5, SHIELD = 6, GRAB = 7, SLAM = 8, DAZED = 9;
    private static final int CD_PUNCH = 0, CD_THROW = 1, CD_PUSH = 2, CD_VOLLEY = 3, CD_SHIELD = 4, CD_GRAB = 5;

    /** How far he lifts blocks from (blocks), how many for a volley and for a shield, the ticks between two of them. */
    private static final int REACH = 5, VOLLEY_BLOCKS = 4, SHIELD_BLOCKS = 4;
    static final int LIFT_STEP = 3;
    /** The volley's charge, the ticks between two of its throws, the push's windup, the time to raise the shield. */
    private static final int RAISE_TIME = 30, VOLLEY_STEP = 5, PUSH_WIND = 5, SHIELD_UP = 14;
    /** How long the shield turns (ticks), what its blocks do to those they touch. */
    static final int SHIELD_TIME = 160;
    static final float SHIELD_DAMAGE = 3;
    /** The grip's windup, how long he holds his catch (ticks), how high (blocks), how long he takes to slam it down. */
    private static final int GRAB_WIND = 9, GRAB_HOLD = 28, SLAM_TIME = 14;
    private static final double GRAB_HEIGHT = 2.6;

    /** data/academy/damage_type/telekinesis.json */
    public static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, AcademyCraft.id("telekinesis"));
    /** The natural blocks he tears out of the ground: data/academy/tags/block/telekinesis_liftable.json. */
    public static final TagKey<Block> LIFTABLE = TagKey.of(RegistryKeys.BLOCK, AcademyCraft.id("telekinesis_liftable"));

    /** The colors: the light of his power, its heart, its motes. */
    public static final int AURA = 0x8F6BFF, CORE = 0xEDE4FF, MOTE = 0xB9A2FF;

    TelekinesisPower() {
        super("telekinesis");
    }

    @Override
    public int color() {
        return AURA;
    }

    private static boolean lv3(EntityRogueEsper e) {
        return e.getLevel() >= 3;
    }

    private static int chargeTime(EntityRogueEsper e) {
        return lv3(e) ? 14 : 20;
    }

    private static double pushRange(EntityRogueEsper e) {
        return lv3(e) ? 5.5 : 4.5;
    }

    /** How long a block takes to reach its place around him (both sides). */
    static int riseTime(EntityRogueEsper e, EntityLiftedBlock.Mode m) {
        return switch (m) {
            case RING -> 14;
            case SHIELD -> 10;
            default -> chargeTime(e) - 4;
        };
    }

    /** The actions during which he holds blocks to throw: out of them, they fall. */
    static boolean holdsBlocks(int action) {
        return action == LIFT || action == RAISE || action == VOLLEY;
    }

    @Override
    public float minRange(EntityRogueEsper e) {
        return e.isLeader() ? 8 : 6;
    }

    @Override
    public float maxRange(EntityRogueEsper e) {
        return e.isLeader() ? 16 : 14;
    }

    // ---- Server

    @Override
    public void chooseAttack(EntityRogueEsper e, LivingEntity t, double dist, boolean canSee) {
        if (e.cooldown(CD_PUNCH) == 0 && e.isInAttackRange(t)) {
            e.swingHand(Hand.MAIN_HAND);
            e.tryAttack(t);
            e.setCooldown(CD_PUNCH, 20);
            return;
        }
        if (!canSee) {
            return;
        }
        if (e.cooldown(CD_PUSH) == 0 && dist < pushRange(e) - 0.5) {
            e.startAction(PUSH);
            return;
        }
        if (lv3(e)) {
            if (e.cooldown(CD_SHIELD) == 0 && (dist < 8 || e.getHealth() < e.getMaxHealth() * 0.7f)) {
                e.startAction(SHIELD);
                return;
            }
            if (e.cooldown(CD_GRAB) == 0 && dist > 3 && dist < 12 && canGrab(t)) {
                e.startAction(GRAB);
                return;
            }
            if (e.cooldown(CD_VOLLEY) == 0 && dist >= 6 && dist <= 22) {
                e.startAction(RAISE);
                return;
            }
        }
        if (e.cooldown(CD_THROW) == 0 && dist >= 2.5 && dist <= 24) {
            e.startAction(LIFT);
        }
    }

    @Override
    public boolean tickAction(EntityRogueEsper e, int action, int ticks, @Nullable LivingEntity t) {
        ServerWorld w = (ServerWorld) e.getWorld();
        Random r = e.getRandom();
        boolean gone = t == null || !t.isAlive();
        switch (action) {
            case LIFT -> {
                if (gone) {   // nobody left to throw it at: it falls (EntityLiftedBlock)
                    e.setCooldown(CD_THROW, 20);
                    return false;
                }
                if (ticks == 0) {
                    e.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 0.6f);
                    lift(w, e, t, EntityLiftedBlock.Mode.HAND, 0, 1);
                }
                List<EntityLiftedBlock> held = held(e);
                if (held.isEmpty()) {   // someone shattered it
                    loseFocus(w, e);
                } else if (ticks >= chargeTime(e)) {
                    throwAt(e, held.get(0), t);
                    e.setCooldown(CD_THROW, (lv3(e) ? 34 : 46) + r.nextInt(20));
                    e.startAction(THROW);
                }
                return true;
            }
            case THROW -> {
                return ticks < 6;
            }
            case PUSH -> {
                if (ticks == 0) {
                    e.playSound(SoundEvents.ENTITY_BREEZE_INHALE, 0.8f, 1.4f);
                } else if (ticks == PUSH_WIND) {
                    push(w, e, gone ? null : t);
                    e.setCooldown(CD_PUSH, lv3(e) ? 90 : 120);
                }
                return ticks < 12;
            }
            case RAISE -> {
                if (gone) {
                    e.setCooldown(CD_VOLLEY, 60);
                    return false;
                }
                if (ticks == 0) {
                    e.playSound(SoundEvents.ENTITY_BREEZE_CHARGE, 1.3f, 0.6f);
                }
                if (ticks % LIFT_STEP == 0 && ticks / LIFT_STEP < VOLLEY_BLOCKS) {
                    lift(w, e, t, EntityLiftedBlock.Mode.RING, ticks / LIFT_STEP, VOLLEY_BLOCKS);
                }
                if (held(e).isEmpty()) {
                    loseFocus(w, e);
                } else if (ticks >= RAISE_TIME) {
                    e.startAction(VOLLEY);
                }
                return true;
            }
            case VOLLEY -> {
                if (!gone && ticks % VOLLEY_STEP == 0) {
                    List<EntityLiftedBlock> held = held(e);
                    if (!held.isEmpty()) {
                        throwAt(e, held.get(0), t);
                    }
                }
                if (gone || ticks >= VOLLEY_STEP * VOLLEY_BLOCKS - 1) {
                    e.setCooldown(CD_VOLLEY, 180);
                    return false;
                }
                return true;
            }
            case SHIELD -> {
                if (ticks == 0) {
                    e.playSound(SoundEvents.ENTITY_BREEZE_WHIRL, 1.2f, 0.7f);
                    e.setCooldown(CD_SHIELD, 400);
                }
                if (ticks % LIFT_STEP == 0 && ticks / LIFT_STEP < SHIELD_BLOCKS) {
                    lift(w, e, t, EntityLiftedBlock.Mode.SHIELD, ticks / LIFT_STEP, SHIELD_BLOCKS);
                }
                return ticks < SHIELD_UP;
            }
            case GRAB -> {
                return grab(w, e, ticks, gone ? null : t);
            }
            case SLAM -> {
                return slam(w, e, ticks, gone ? null : t);
            }
            case DAZED -> {
                return ticks < dazedTime(e);
            }
            default -> {
                return false;
            }
        }
    }

    private static int dazedTime(EntityRogueEsper e) {
        return lv3(e) ? 10 : 16;
    }

    @Override
    public Movement movement(int action) {
        return switch (action) {
            case LIFT, SHIELD -> Movement.SLOW;
            case THROW -> Movement.FREE;
            default -> Movement.ROOTED;
        };
    }

    /** His punches carry a shove of his power. */
    @Override
    public void onMeleeHit(EntityRogueEsper e, Entity target) {
        if (target instanceof LivingEntity le && !VecReflection.reflects(le)) {
            le.takeKnockback(0.6, e.getX() - le.getX(), e.getZ() - le.getZ());
            le.velocityModified = true;
        }
        e.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 0.8f);
    }

    /** Hit hard enough while he concentrates (a Level 2: any blow), he loses what he holds. */
    @Override
    public void onHurt(EntityRogueEsper e) {
        int a = e.getAction();
        if ((holdsBlocks(a) || a == GRAB) && e.getActionDamage() >= (lv3(e) ? 5 : 1)) {
            loseFocus((ServerWorld) e.getWorld(), e);
        }
    }

    private static void loseFocus(ServerWorld w, EntityRogueEsper e) {
        for (EntityLiftedBlock b : held(e)) {
            b.letGo();
        }
        switch (e.getAction()) {
            case RAISE, VOLLEY -> e.setCooldown(CD_VOLLEY, 120);
            case GRAB -> e.setCooldown(CD_GRAB, 120);
            default -> e.setCooldown(CD_THROW, 40);
        }
        e.setAim(Vec3d.ZERO);
        e.actionPoint = null;
        e.startAction(DAZED);
        Vec3d p = e.getEyePos();
        w.spawnParticles(GunhaParticles.spark(MOTE, 0.08f), p.x, p.y, p.z, 14, 0.3, 0.3, 0.3, 0.12);
        e.playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.8f);
    }

    /** The blocks he holds to throw them, the first lifted first (not those of his shield, which turn by themselves). */
    private static List<EntityLiftedBlock> held(EntityRogueEsper e) {
        List<EntityLiftedBlock> l = new ArrayList<>(e.getWorld().getEntitiesByClass(EntityLiftedBlock.class,
                e.getBoundingBox().expand(12), b -> b.getOwner() == e &&
                        (b.getMode() == EntityLiftedBlock.Mode.HAND || b.getMode() == EntityLiftedBlock.Mode.RING)));
        l.sort(Comparator.comparingInt(EntityLiftedBlock::getIndex));
        return l;
    }

    // ---- The blocks he lifts

    /** A block to lift: torn out of the ground for real, or a copy of it (the floor stays whole). */
    private record Source(BlockPos pos, BlockState state, boolean real, double score) {}

    private static void lift(ServerWorld w, EntityRogueEsper e, @Nullable LivingEntity t, EntityLiftedBlock.Mode m, int i, int n) {
        Source s = find(w, e, t);
        BlockPos p = s.pos();
        BlockState b = s.state();
        if (s.real()) {
            if (!w.getBlockState(p.up()).isAir()) {
                w.breakBlock(p.up(), true, e);   // the grass or the snow on it
                b = w.getBlockState(p);
            }
            w.removeBlock(p, false);
            w.emitGameEvent(GameEvent.BLOCK_DESTROY, p, GameEvent.Emitter.of(e, b));
        }
        w.spawnEntity(new EntityLiftedBlock(w, e, p, b, s.real(), m, i, n));
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, b), p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5,
                26, 0.35, 0.05, 0.35, 0.12);
        BlockSoundGroup g = b.getSoundGroup();
        w.playSound(null, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, g.getBreakSound(), SoundCategory.HOSTILE,
                (g.getVolume() + 1) / 2, g.getPitch() * 0.6f);
    }

    /**
     * Looks for a block on the ground around him: rather on his target's side, rather one that sticks out (those he threw
     * before: the ground evens out again). Natural ground is torn out if mobs may change the world, the rest is copied.
     */
    private static Source find(ServerWorld w, EntityRogueEsper e, @Nullable LivingEntity t) {
        boolean grief = w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING);
        Random r = e.getRandom();
        Vec3d to = flat(t == null ? Vec3d.ZERO : t.getPos().subtract(e.getPos()), e);
        BlockPos feet = e.getBlockPos();
        List<Source> torn = new ArrayList<>(), copies = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; ++dx) {
            for (int dz = -REACH; dz <= REACH; ++dz) {
                double d = Math.sqrt(dx * dx + dz * dz);
                BlockPos p = d < 1.9 || d > REACH + 0.2 ? null : ground(w, feet.add(dx, 0, dz));
                if (p == null) {
                    continue;
                }
                BlockState s = w.getBlockState(p);
                if (s.hasBlockEntity() || s.getHardness(w, p) < 0 || s.getRenderType() != BlockRenderType.MODEL) {
                    continue;
                }
                int out = 0;
                for (Direction side : Direction.Type.HORIZONTAL) {
                    out += open(w.getBlockState(p.offset(side))) ? 1 : 0;
                }
                double score = r.nextDouble() + 0.45 * (dx * to.x + dz * to.z) / d + 0.3 * out - 0.05 * d;
                if (grief && s.isIn(LIFTABLE) && canRemove(w, p)) {
                    torn.add(new Source(p, s, true, score));
                } else if (s.isOpaqueFullCube(w, p)) {
                    copies.add(new Source(p, s, false, score));
                }
            }
        }
        for (List<Source> l : List.of(torn, copies)) {
            l.sort(Comparator.comparingDouble(Source::score).reversed());
            for (Source s : l) {
                if (clear(w, e, e.getEyePos(), Vec3d.ofBottomCenter(s.pos()).add(0, 1.15, 0)) &&
                        w.getEntitiesByClass(LivingEntity.class, new Box(s.pos()).offset(0, 0.6, 0), LivingEntity::isAlive)
                                .isEmpty()) {   // he sees it, and nobody stands on it
                    return s;
                }
            }
        }
        return new Source(feet.down(), Blocks.STONE.getDefaultState(), false, 0);
    }

    /** The block on top of the ground in a column, from 2 blocks above his feet to 4 below; null if it is covered. */
    @Nullable
    private static BlockPos ground(World w, BlockPos column) {
        for (int dy = 2; dy >= -4; --dy) {
            BlockPos p = column.up(dy);
            BlockState s = w.getBlockState(p);
            if (!open(s)) {
                return open(w.getBlockState(p.up())) && !s.getCollisionShape(w, p).isEmpty() ? p : null;
            }
        }
        return null;
    }

    /** Nothing, or something that a block can replace (grass, snow): not a flower, a torch, a crop, water... */
    private static boolean open(BlockState s) {
        return s.isAir() || s.isReplaceable() && s.getFluidState().isEmpty();
    }

    /** Its hole would let no water nor lava in, and isn't at the bottom of another (they stay one block deep). */
    private static boolean canRemove(World w, BlockPos p) {
        int walls = 0;
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockPos q = p.offset(d);
            if (!w.getFluidState(q).isEmpty()) {
                return false;
            }
            walls += open(w.getBlockState(q.up())) ? 0 : 1;
        }
        return walls < 3;
    }

    private static boolean clear(World w, Entity e, Vec3d a, Vec3d b) {
        return w.raycast(new RaycastContext(a, b, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e))
                .getType() == HitResult.Type.MISS;
    }

    /** The horizontal direction of a vector (where he faces if it has none). */
    private static Vec3d flat(Vec3d v, EntityRogueEsper e) {
        Vec3d h = new Vec3d(v.x, 0, v.z);
        return h.lengthSquared() < 1e-4 ? Vec3d.fromPolar(0, e.getBodyYaw()) : h.normalize();
    }

    /** Throws a block at his target, aimed high enough for its fall; a Level 3 aims at where the target is going. */
    static void throwAt(EntityRogueEsper e, EntityLiftedBlock b, LivingEntity t) {
        boolean l3 = lv3(e);
        Random r = e.getRandom();
        double speed = l3 ? 1.25 : 1.0, miss = l3 ? 0.015 : 0.035;
        Vec3d from = b.center(), to = t.getPos().add(0, t.getHeight() * 0.55, 0);
        if (!clear(e.getWorld(), e, from, to)) {
            from = e.bodyPoint(0.3, 1.75, 0.7);   // leaves or a roof around it: from in front of him
        }
        if (l3) {
            double time = Math.min(from.distanceTo(to) / speed, 20) * 0.75;
            to = to.add(t.getMovement().x * time, 0, t.getMovement().z * time);
        }
        Vec3d d = to.subtract(from);
        double n = Math.max(1, d.length() / speed);
        b.launch(from, new Vec3d(d.x / n + r.nextGaussian() * miss,
                d.y / n + EntityLiftedBlock.GRAVITY * (n - 1) / 2 + r.nextGaussian() * miss * 0.5,
                d.z / n + r.nextGaussian() * miss), (l3 ? 4 : 3) + b.getWeight());
        e.playSound(SoundEvents.ENTITY_BREEZE_SHOOT, 1, 0.7f + r.nextFloat() * 0.15f);
    }

    // ---- The push

    /** A wave of his power in front of him: it throws back those in it (half as far behind a shield) and what flies. */
    private static void push(ServerWorld w, EntityRogueEsper e, @Nullable LivingEntity t) {
        double range = pushRange(e), force = lv3(e) ? 1.35 : 0.95;
        Random r = e.getRandom();
        Vec3d from = e.getPos().add(0, e.getHeight() * 0.6, 0);
        Vec3d dir = flat(t == null ? Vec3d.ZERO : t.getPos().subtract(e.getPos()), e);
        DamageSource src = e.getDamageSources().create(DAMAGE, e);
        for (Entity x : w.getOtherEntities(e, new Box(from, from).expand(range + 1, 2.5, range + 1),
                x -> x.isAlive() && !x.isSpectator() && !EntityRogueEsper.allies(e, x))) {
            Vec3d out = flat(x.getPos().subtract(e.getPos()), e);
            double d = Math.max(0, Math.hypot(x.getX() - e.getX(), x.getZ() - e.getZ()) - x.getWidth() * 0.5);
            if (d > range || d > 0.5 && out.dotProduct(dir) < 0.4 || !clear(w, e, from, x.getBoundingBox().getCenter())) {
                continue;
            }
            double k = force * (1 - 0.4 * d / range);
            if (x instanceof LivingEntity le) {
                if (VecReflection.reflects(le) || le instanceof PlayerEntity p && p.getAbilities().invulnerable) {
                    continue;
                }
                k *= (le.blockedByShield(src) ? 0.5 : 1) * (1 - le.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE));
                le.damage(src, lv3(e) ? 3 : 2);
                le.addVelocity(out.x * k, 0.3 * Math.min(1, k), out.z * k);   // even if he was hurt a moment ago
            } else if (x instanceof ProjectileEntity p && !EntityRogueEsper.allies(e, p.getOwner())) {
                p.setVelocity(out.multiply(Math.max(0.6, p.getVelocity().length())).add(0, 0.1, 0));
                p.velocityDirty = true;
            } else {
                continue;
            }
            x.velocityModified = true;
        }
        BlockStateParticleEffect dust = new BlockStateParticleEffect(ParticleTypes.BLOCK, w.getBlockState(e.getSteppingPos()));
        for (int i = 0; i < 18; ++i) {
            Vec3d v = dir.rotateY((r.nextFloat() - 0.5f) * 1.9f), p = e.getPos().add(v.multiply(0.6 + r.nextDouble() * range * 0.6));
            w.spawnParticles(GunhaParticles.spark(MOTE, 0.1f), p.x, p.y + 0.5 + r.nextDouble(), p.z, 0, v.x, 0.05, v.z, 0.5);
            w.spawnParticles(dust, p.x, p.y + 0.1, p.z, 2, 0.2, 0.05, 0.2, 0.15);
        }
        Vec3d g = from.add(dir.multiply(1.4));
        w.spawnParticles(ParticleTypes.GUST, g.x, g.y, g.z, 1, 0, 0, 0, 0);
        e.playSound(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), 1.2f, 0.7f);
    }

    // ---- The grip

    /** Someone he can lift: about the size of a player, not protected by a Vector Reflection. */
    private static boolean canGrab(LivingEntity t) {
        return t.getWidth() * t.getWidth() * t.getHeight() < 1.6f && !t.isSpectator() && !VecReflection.reflects(t) &&
                t.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE) < 0.9;
    }

    /** He holds out his hand, then lifts his target and keeps it in the air. Hurt, or out of his sight, he lets go. */
    private static boolean grab(ServerWorld w, EntityRogueEsper e, int ticks, @Nullable LivingEntity t) {
        if (t == null || !canGrab(t) || !e.canSee(t) || e.distanceTo(t) > 16 ||
                ticks > GRAB_WIND && (e.actionPoint == null || t.squaredDistanceTo(e.actionPoint) > 6 * 6)) {
            e.setCooldown(CD_GRAB, 120);
            e.setAim(Vec3d.ZERO);
            e.actionPoint = null;
            return false;
        }
        Vec3d c = t.getBoundingBox().getCenter();
        e.setAim(c.subtract(e.bodyPoint(0.3, 1.38, 0.75)).normalize());
        w.spawnParticles(GunhaParticles.spark(MOTE, 0.08f), c.x, c.y, c.z, ticks < GRAB_WIND ? 2 : 4, t.getWidth() * 0.6,
                t.getHeight() * 0.35, t.getWidth() * 0.6, 0.02);
        if (ticks == 0) {
            e.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f, 0.8f);
        } else if (ticks == GRAB_WIND) {
            t.stopRiding();
            Vec3d head = t.getPos().add(0, t.getHeight(), 0);
            HitResult roof = w.raycast(new RaycastContext(head, head.add(0, GRAB_HEIGHT, 0), RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, t));
            double up = roof.getType() == HitResult.Type.MISS ? GRAB_HEIGHT : Math.max(0, roof.getPos().y - head.y - 0.15);
            e.actionPoint = t.getPos().add(0, up, 0);
            e.playSound(SoundEvents.ENTITY_SHULKER_SHOOT, 1.2f, 0.6f);
        }
        if (ticks >= GRAB_WIND) {
            Vec3d v = e.actionPoint.subtract(t.getPos()).multiply(0.25);
            double l = v.length();
            t.setVelocity(l > 0.5 ? v.multiply(0.5 / l) : v);
            t.velocityModified = true;
            t.fallDistance = 0;
        }
        if (ticks >= GRAB_WIND + GRAB_HOLD) {
            e.startAction(SLAM);
        }
        return true;
    }

    /** He throws his catch to the ground. */
    private static boolean slam(ServerWorld w, EntityRogueEsper e, int ticks, @Nullable LivingEntity t) {
        e.setCooldown(CD_GRAB, 280);
        boolean lost = t == null || e.actionPoint == null || t.squaredDistanceTo(e.actionPoint) > 8 * 8 || VecReflection.reflects(t);
        if (!lost) {
            t.fallDistance = 0;   // only the slam hurts, once
            if (ticks == 0) {
                t.setVelocity(0, -1.3, 0);
                t.velocityModified = true;
                e.playSound(SoundEvents.ENTITY_BREEZE_SHOOT, 1, 0.5f);
            }
        }
        boolean down = !lost && ticks >= 2 && t.isOnGround();
        if (down) {
            t.damage(e.getDamageSources().create(DAMAGE, e), 5);
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, w.getBlockState(t.getSteppingPos())), t.getX(),
                    t.getY() + 0.1, t.getZ(), 40, 0.7, 0.05, 0.7, 0.2);
            w.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ITEM_MACE_SMASH_GROUND, SoundCategory.HOSTILE, 1, 0.8f);
        }
        if (lost || down || ticks >= SLAM_TIME) {
            e.setAim(Vec3d.ZERO);
            e.actionPoint = null;
            return false;
        }
        return true;
    }

    // ---- Both sides: the poses

    @Override
    public EsperPose pose(int action) {
        return switch (action) {
            case LIFT -> EsperPose.LIFT;
            case THROW -> EsperPose.THROW;
            case PUSH -> EsperPose.PUSH;
            case RAISE, SHIELD -> EsperPose.LIFT_BOTH;
            case VOLLEY -> EsperPose.BARRAGE;
            case GRAB -> EsperPose.GRIP;
            case SLAM -> EsperPose.SLAM;
            case DAZED -> EsperPose.STAGGER;
            default -> EsperPose.NONE;
        };
    }

    @Override
    public int duration(EntityRogueEsper e, int action) {
        return switch (action) {
            case LIFT -> chargeTime(e);
            case THROW -> 6;
            case PUSH -> 12;
            case RAISE -> RAISE_TIME;
            case VOLLEY -> VOLLEY_STEP * VOLLEY_BLOCKS;
            case SHIELD -> SHIELD_UP;
            case GRAB -> GRAB_WIND + GRAB_HOLD;
            case SLAM -> SLAM_TIME;
            case DAZED -> dazedTime(e);
            default -> 1;
        };
    }

    // ---- Client

    @Override
    public void clientTick(EntityRogueEsper e, int action, int ticks) {
        World w = e.getWorld();
        Random r = e.getRandom();
        boolean fight = e.isAttacking() || action != 0;
        if (e.clientPebble == null || e.clientTrick == 0 && e.clientTrickPose < 0.02f) {   // a bit of the ground under him
            BlockPos p = e.getSteppingPos();
            BlockState s = w.getBlockState(p);
            e.clientPebble = s.isOpaqueFullCube(w, p) && s.getRenderType() == BlockRenderType.MODEL ? s :
                    Blocks.STONE.getDefaultState();
        }
        if (action == GRAB && e.getAim().lengthSquared() > 0.5) {   // the thread of his power, from his hand to his catch
            Vec3d h = e.clientHand(true), d = e.getAim().multiply(0.9);
            for (int i = 0; i < 2; ++i) {
                w.addParticle(GunhaParticles.spark(MOTE, 0.05f), h.x, h.y, h.z, d.x + r.nextGaussian() * 0.05,
                        d.y + r.nextGaussian() * 0.05, d.z + r.nextGaussian() * 0.05);
            }
            return;
        }
        if (action == 0 ? fight && r.nextInt(e.isLeader() ? 3 : 6) == 0 : action != DAZED && r.nextInt(2) == 0) {
            Vec3d h = e.clientHand(action == LIFT || action == THROW || r.nextBoolean());   // motes rising from his hands
            w.addParticle(GunhaParticles.spark(MOTE, 0.05f), h.x + r.nextGaussian() * 0.1, h.y, h.z + r.nextGaussian() * 0.1, 0,
                    0.04, 0);
        }
        if (fight) {
            e.clientTrick = 0;
        } else if (e.clientTrick > 0) {   // out of a fight: a pebble floats over his palm
            if (--e.clientTrick % 5 == 0 && e.clientTrickPose > 0.6f) {
                Vec3d h = e.clientHand(true);
                w.addParticle(GunhaParticles.spark(MOTE, 0.03f), h.x + r.nextGaussian() * 0.06, h.y + 0.05,
                        h.z + r.nextGaussian() * 0.06, 0, 0.03, 0);
            }
        } else if (r.nextInt(400) == 0) {
            e.clientTrick = 60 + r.nextInt(50);
        }
    }

    @Override
    public boolean playsWithPebble() {
        return true;
    }

    @Override
    @Nullable
    public HandGlow handGlow(EntityRogueEsper e, int action, float ticks) {
        float p = 0.07f + 0.1f * MathHelper.clamp(ticks / 10, 0, 1);
        return switch (action) {
            case LIFT, GRAB -> new HandGlow(p, 0, 0, AURA, CORE);
            case PUSH, RAISE, VOLLEY, SHIELD -> new HandGlow(p, p, 0, AURA, CORE);
            case SLAM -> ticks < 6 ? new HandGlow(0.17f, 0, 0, AURA, CORE) : null;
            case 0 -> e.isAttacking() && e.isLeader() ? new HandGlow(0.08f, 0.08f, 0, AURA, CORE) : null;
            default -> null;
        };
    }

}
