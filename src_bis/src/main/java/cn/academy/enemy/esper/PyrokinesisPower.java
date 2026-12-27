package cn.academy.enemy.esper;

import cn.academy.AcademyCraft;
import cn.academy.enemy.sogiita.GunhaParticles;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Pyrokinesis, the first power of the rogue espers (the user's choice, after Okahara Ryouta and the fire espers of the
 * wiki). Level 2: flaming punches, homing fireballs, a jet of flames up close. Level 3 (the gang leaders): stronger and
 * faster, plus a volley of three fireballs, a wall of flames between him and his target, and an explosive dash to get
 * away. Immune to fire; no fire in water. Spec: ROGUE_ESPER.md.
 */
public final class PyrokinesisPower extends EsperPower {

    public static final int FIREBALL = 1, THROW = 2, JET = 3, VOLLEY = 4, VOLLEY_THROW = 5, WALL = 6, DASH = 7;
    private static final int CD_PUNCH = 0, CD_FIREBALL = 1, CD_JET = 2, CD_VOLLEY = 3, CD_WALL = 4, CD_DASH = 5;
    /** The jet's windup before the flames come out, the volley's charge (ticks). */
    private static final int JET_WIND = 6, VOLLEY_CHARGE = 24;

    /** The damage of the jet and of the wall (data/academy/damage_type/pyrokinesis.json, tagged is_fire). */
    public static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, AcademyCraft.id("pyrokinesis"));

    /** The colors: the halo of the flames, their heart, the embers. */
    public static final int FLAME = 0xFF6A1A, CORE = 0xFFE7A0, EMBER = 0xFFA030;

    PyrokinesisPower() {
        super("pyrokinesis");
    }

    @Override
    public int color() {
        return FLAME;
    }

    @Override
    public boolean isFireImmune() {
        return true;
    }

    private static boolean lv3(EntityRogueEsper e) {
        return e.getLevel() >= 3;
    }

    private static int chargeTime(EntityRogueEsper e) {
        return lv3(e) ? 12 : 16;
    }

    private static int jetTime(EntityRogueEsper e) {
        return lv3(e) ? 24 : 20;
    }

    private static double jetRange(EntityRogueEsper e) {
        return lv3(e) ? 5 : 4.5;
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
        if (!canSee || e.isTouchingWater()) {   // no fire in the water
            return;
        }
        if (lv3(e)) {
            if (e.cooldown(CD_DASH) == 0 && (dist < 3.5 || dist < 6 && e.getHealth() < e.getMaxHealth() * 0.5f)) {
                e.startAction(DASH);
                return;
            }
            if (e.cooldown(CD_WALL) == 0 && dist > 3 && dist < 7) {
                e.startAction(WALL);
                return;
            }
        }
        if (e.cooldown(CD_JET) == 0 && dist < jetRange(e) - 0.5) {
            e.startAction(JET);
            return;
        }
        if (lv3(e) && e.cooldown(CD_VOLLEY) == 0 && dist >= 6 && dist <= 22) {
            e.startAction(VOLLEY);
            return;
        }
        if (e.cooldown(CD_FIREBALL) == 0 && dist >= 2.5 && dist <= 24) {
            e.startAction(FIREBALL);
        }
    }

    @Override
    public boolean tickAction(EntityRogueEsper e, int action, int ticks, @Nullable LivingEntity t) {
        ServerWorld w = (ServerWorld) e.getWorld();
        Random r = e.getRandom();
        boolean gone = t == null || !t.isAlive();
        switch (action) {
            case FIREBALL -> {
                if (gone || e.isTouchingWater()) {
                    fizzle(w, e.bodyPoint(0.37, 1.45, 0.45));
                    e.setCooldown(CD_FIREBALL, 20);
                    return false;
                }
                if (ticks == 0) {
                    e.playSound(SoundEvents.ITEM_FIRECHARGE_USE, 0.7f, 0.65f + r.nextFloat() * 0.1f);
                }
                if (ticks >= chargeTime(e)) {
                    Vec3d from = e.bodyPoint(0.4, 1.8, 0.3);
                    shoot(e, from, aimAt(from, t), t);
                    e.playSound(SoundEvents.ENTITY_BLAZE_SHOOT, 1, 1.05f + r.nextFloat() * 0.2f);
                    e.setCooldown(CD_FIREBALL, (lv3(e) ? 34 : 44) + r.nextInt(20));
                    e.startAction(THROW);
                }
                return true;
            }
            case THROW -> {
                return ticks < 6;
            }
            case JET -> {
                if (e.isTouchingWater()) {
                    fizzle(w, e.bodyPoint(0.3, 1.38, 0.75));
                    e.setCooldown(CD_JET, 40);
                    return false;
                }
                Vec3d from = e.bodyPoint(0.3, 1.38, 0.75);
                if (!gone) {   // it follows the target, at most 9 degrees a tick: one can sidestep it
                    Vec3d want = aimAt(from, t), aim = e.getAim();
                    e.setAim(ticks == 0 || aim.lengthSquared() < 0.5 ? want : EntityEsperFireball.turn(aim, want, 9));
                }
                if (ticks == 0) {
                    e.playSound(SoundEvents.ITEM_FIRECHARGE_USE, 1, 0.8f);
                }
                int k = ticks - JET_WIND;
                if (k >= 0) {
                    if (k % 8 == 0) {
                        e.playSound(SoundEvents.ENTITY_BLAZE_BURN, 1.2f, 0.7f + r.nextFloat() * 0.3f);
                    }
                    if (k % 10 == 0) {
                        burnCone(w, e, from, e.getAim(), jetRange(e), lv3(e) ? 3 : 2, lv3(e) ? 4 : 2);
                    }
                    if (k >= jetTime(e)) {
                        e.setCooldown(CD_JET, lv3(e) ? 80 : 100);
                        e.setAim(Vec3d.ZERO);
                        return false;
                    }
                }
                return true;
            }
            case VOLLEY -> {
                if (gone || e.isTouchingWater()) {
                    fizzle(w, e.bodyPoint(0, 2.2, 0.1));
                    e.setCooldown(CD_VOLLEY, 60);
                    return false;
                }
                if (ticks == 0) {
                    e.playSound(SoundEvents.ITEM_FIRECHARGE_USE, 1.2f, 0.55f);
                } else if (ticks % 6 == 0) {
                    e.playSound(SoundEvents.BLOCK_FIRE_AMBIENT, 1.5f, 0.8f + r.nextFloat() * 0.4f);
                }
                if (ticks >= VOLLEY_CHARGE) {
                    e.startAction(VOLLEY_THROW);
                }
                return true;
            }
            case VOLLEY_THROW -> {
                if (ticks % 3 == 0 && ticks <= 6) {   // three fireballs in a fan, left, middle, right
                    Vec3d from = e.bodyPoint(0, 1.75, 0.5);
                    Vec3d dir = gone ? Vec3d.fromPolar(e.getPitch(), e.getHeadYaw()) : aimAt(from, t);
                    dir = dir.rotateY((float) Math.toRadians((ticks / 3 - 1) * 15f));
                    shoot(e, from, dir, gone ? null : t);
                    e.playSound(SoundEvents.ENTITY_BLAZE_SHOOT, 1, 0.9f + ticks * 0.05f);
                }
                if (ticks >= 10) {
                    e.setCooldown(CD_VOLLEY, 160);
                    return false;
                }
                return true;
            }
            case WALL -> {
                if (ticks == 6) {
                    if (gone) {
                        e.setCooldown(CD_WALL, 60);
                        return false;
                    }
                    raiseWall(w, e, t);
                    e.setCooldown(CD_WALL, 300);
                }
                return ticks < 12;
            }
            case DASH -> {
                if (ticks == 3) {
                    dash(w, e, gone ? null : t);
                    e.setCooldown(CD_DASH, 200);
                }
                e.fallDistance = 0;
                return ticks < 14 || !e.isOnGround() && ticks < 40;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public Movement movement(int action) {
        return switch (action) {
            case FIREBALL, JET -> Movement.SLOW;
            case THROW -> Movement.FREE;
            default -> Movement.ROOTED;
        };
    }

    @Override
    public void onMeleeHit(EntityRogueEsper e, Entity target) {
        if (e.isTouchingWater()) {
            return;
        }
        if (!target.isFireImmune()) {
            target.setOnFireFor(lv3(e) ? 4 : 2);
        }
        if (e.getWorld() instanceof ServerWorld w) {
            Vec3d p = e.bodyPoint(0.3, 1.3, 0.8);
            w.spawnParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 8, 0.1, 0.1, 0.1, 0.06);
            w.spawnParticles(GunhaParticles.burst(FLAME, 0.3f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        e.playSound(SoundEvents.ITEM_FIRECHARGE_USE, 0.5f, 1.4f);
    }

    /** A fireball from a point along a direction, chasing target (null: straight). */
    private static void shoot(EntityRogueEsper e, Vec3d from, Vec3d dir, @Nullable LivingEntity target) {
        boolean l3 = lv3(e);
        EntityEsperFireball fb = new EntityEsperFireball(e.getWorld(), e, target, l3 ? 5 : 4, l3 ? 4 : 3, l3 ? 4.5f : 3f,
                0.5, l3 ? 0.42f : 0.34f);
        fb.launch(from, dir);
        e.getWorld().spawnEntity(fb);
    }

    private static Vec3d aimAt(Vec3d from, LivingEntity t) {
        Vec3d d = t.getPos().add(0, t.getHeight() * 0.5, 0).subtract(from);
        return d.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : d.normalize();
    }

    /** The jet: those in a cone of flames (20 degrees off its axis, a little wider for big ones), in sight. */
    private static void burnCone(ServerWorld w, EntityRogueEsper e, Vec3d from, Vec3d dir, double range, float damage,
                                 float fire) {
        if (dir.lengthSquared() < 0.5) {
            return;
        }
        DamageSource src = e.getDamageSources().create(DAMAGE, e);
        double tan = Math.tan(Math.toRadians(20));
        for (LivingEntity le : w.getEntitiesByClass(LivingEntity.class, new Box(from, from).expand(range + 1),
                x -> x != e && x.isAlive() && !EntityRogueEsper.allies(e, x) && !x.isSpectator())) {
            Vec3d c = le.getPos().add(0, le.getHeight() * 0.5, 0), to = c.subtract(from);
            double d = to.length(), half = le.getWidth() * 0.5;
            if (d > range + half) {
                continue;
            }
            if (d > 0.8) {
                double along = to.dotProduct(dir);
                double off = Math.sqrt(Math.max(0, d * d - along * along));
                if (along <= 0 || off > along * tan + 0.35 + half) {
                    continue;
                }
            }
            if (w.raycast(new RaycastContext(from, c, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e))
                    .getType() != HitResult.Type.MISS) {
                continue;
            }
            if (le.damage(src, damage) && !le.isFireImmune()) {
                le.setOnFireFor(fire);
            }
        }
    }

    /** The wall of flames: 2.5 blocks in front of him, toward his target, on the ground. */
    private static void raiseWall(ServerWorld w, EntityRogueEsper e, LivingEntity t) {
        Vec3d h = new Vec3d(t.getX() - e.getX(), 0, t.getZ() - e.getZ());
        h = h.lengthSquared() < 1e-4 ? Vec3d.fromPolar(0, e.getBodyYaw()) : h.normalize();
        Vec3d c = e.getPos().add(h.multiply(2.5));
        float yaw = (float) (MathHelper.atan2(-h.x, h.z) * MathHelper.DEGREES_PER_RADIAN);
        w.spawnEntity(new EntityFlameWall(w, e, c.x, groundY(w, c, e.getY()), c.z, yaw, 5, 2.5f, 100, 2, 4));
        w.spawnParticles(GunhaParticles.burst(FLAME, 0.5f), c.x, e.getY() + 0.4, c.z, 6, 1.2, 0.2, 1.2, 0);
        w.playSound(null, c.x, c.y, c.z, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.HOSTILE, 1.3f, 0.6f);
        w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, 1, 0.55f);
    }

    /** The floor under a point, looked for from 2 blocks above y0 to 3 below (y0 if there is none). */
    private static double groundY(World w, Vec3d c, double y0) {
        for (int dy = 2; dy >= -3; --dy) {
            BlockPos p = BlockPos.ofFloored(c.x, y0 + dy, c.z), below = p.down();
            if (w.getBlockState(p).getCollisionShape(w, p).isEmpty() &&
                    !w.getBlockState(below).getCollisionShape(w, below).isEmpty()) {
                return p.getY();
            }
        }
        return y0;
    }

    /**
     * The explosive dash: a blast of flames under his feet (no block broken) that burns and throws back those around
     * him, and launches him 6 to 8 blocks away from his target, a little to the side.
     */
    private static void dash(ServerWorld w, EntityRogueEsper e, @Nullable LivingEntity t) {
        Vec3d at = e.getPos();
        w.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.4, 0.1, 0.4, 0);
        GunhaParticles.explosion(w, at.add(0, 0.4, 0), 0.7f, 10, 0.7, FLAME);
        w.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 0.2, at.z, 30, 0.8, 0.1, 0.8, 0.08);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 0.8f, 1.35f);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, 1, 0.7f);
        DamageSource src = e.getDamageSources().create(DamageTypes.PLAYER_EXPLOSION, e, e);
        for (LivingEntity le : w.getEntitiesByClass(LivingEntity.class, new Box(at, at).expand(2.5, 1.5, 2.5),
                x -> x != e && x.isAlive() && !EntityRogueEsper.allies(e, x) && !x.isSpectator())) {
            if (le.squaredDistanceTo(at) > 2.5 * 2.5 + 1) {
                continue;
            }
            if (le.damage(src, 3)) {
                if (!le.isFireImmune()) {
                    le.setOnFireFor(2);
                }
                Vec3d push = new Vec3d(le.getX() - at.x, 0, le.getZ() - at.z);
                push = push.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : push.normalize();
                le.addVelocity(push.x * 0.8, 0.35, push.z * 0.8);
                le.velocityModified = true;
            }
        }
        Vec3d away = t == null ? Vec3d.fromPolar(0, e.getBodyYaw() + 180) : new Vec3d(e.getX() - t.getX(), 0, e.getZ() - t.getZ());
        away = away.lengthSquared() < 1e-4 ? Vec3d.fromPolar(0, e.getBodyYaw() + 180) : away.normalize();
        away = away.rotateY((float) Math.toRadians((e.getRandom().nextFloat() - 0.5f) * 100));
        e.setVelocity(away.x * 0.95, 0.42, away.z * 0.95);
        e.velocityDirty = true;
        e.fallDistance = 0;
    }

    /** Fire goes out (in water): steam, a hiss. */
    private static void fizzle(ServerWorld w, Vec3d p) {
        w.spawnParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 6, 0.15, 0.15, 0.15, 0.02);
        w.playSound(null, p.x, p.y, p.z, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 0.5f, 1.6f);
    }

    // ---- Both sides: the poses

    @Override
    public EsperPose pose(int action) {
        return switch (action) {
            case FIREBALL -> EsperPose.CHARGE;
            case THROW -> EsperPose.THROW;
            case JET -> EsperPose.CHANNEL;
            case VOLLEY -> EsperPose.CHARGE_BOTH;
            case VOLLEY_THROW -> EsperPose.THROW_BOTH;
            case WALL -> EsperPose.SWEEP;
            case DASH -> EsperPose.BLAST;
            default -> EsperPose.NONE;
        };
    }

    @Override
    public int duration(EntityRogueEsper e, int action) {
        return switch (action) {
            case FIREBALL -> chargeTime(e);
            case THROW -> 6;
            case JET -> JET_WIND + jetTime(e);
            case VOLLEY -> VOLLEY_CHARGE;
            case VOLLEY_THROW -> 10;
            case WALL -> 12;
            case DASH -> 14;
            default -> 1;
        };
    }

    // ---- Client

    @Override
    public void clientTick(EntityRogueEsper e, int action, int ticks) {
        World w = e.getWorld();
        Random r = e.getRandom();
        Vec3d rh = e.clientHand(true);
        switch (action) {
            case FIREBALL -> {   // the flame grows in his hand: embers and little flames rising from it
                float p = Math.min(1, ticks / (float) chargeTime(e));
                if (r.nextFloat() < 0.4f + 0.5f * p) {
                    w.addParticle(GunhaParticles.spark(EMBER, 0.06f), rh.x, rh.y, rh.z, r.nextGaussian() * 0.03,
                            0.04 + r.nextDouble() * 0.04, r.nextGaussian() * 0.03);
                }
                if (r.nextInt(3) == 0) {
                    w.addParticle(ParticleTypes.SMALL_FLAME, rh.x + r.nextGaussian() * 0.06, rh.y + 0.05,
                            rh.z + r.nextGaussian() * 0.06, 0, 0.03, 0);
                }
            }
            case JET -> {
                Vec3d d = e.getAim();
                if (ticks < JET_WIND || d.lengthSquared() < 0.5) {   // windup: sparks gathering in his palm
                    if (r.nextInt(2) == 0) {
                        w.addParticle(GunhaParticles.spark(EMBER, 0.05f), rh.x + r.nextGaussian() * 0.2,
                                rh.y + r.nextGaussian() * 0.2, rh.z + r.nextGaussian() * 0.2, 0, 0, 0);
                    }
                    return;
                }
                double range = jetRange(e);
                for (int i = 0; i < 5; ++i) {   // puffs of flame thrown along the jet (they slow down by 0.7 a tick)
                    double sp = (range * 0.3) * (0.75 + r.nextDouble() * 0.45);
                    Vec3d v = d.multiply(sp).add(r.nextGaussian() * 0.08, r.nextGaussian() * 0.08 + 0.02, r.nextGaussian() * 0.08);
                    int c = r.nextInt(3) == 0 ? CORE : r.nextBoolean() ? FLAME : EMBER;
                    w.addParticle(GunhaParticles.burst(c, 0.14f + r.nextFloat() * 0.16f), rh.x, rh.y, rh.z, v.x, v.y, v.z);
                }
                for (int i = 0; i < 3; ++i) {
                    Vec3d v = d.multiply(0.3 + r.nextDouble() * 0.15).add(r.nextGaussian() * 0.04, r.nextGaussian() * 0.04,
                            r.nextGaussian() * 0.04);
                    w.addParticle(ParticleTypes.FLAME, rh.x, rh.y, rh.z, v.x, v.y, v.z);
                }
                if (r.nextInt(2) == 0) {
                    Vec3d end = rh.add(d.multiply(range * (0.7 + r.nextDouble() * 0.3)));
                    w.addParticle(ParticleTypes.SMOKE, end.x, end.y, end.z, d.x * 0.05, 0.03, d.z * 0.05);
                }
            }
            case VOLLEY -> {   // the big fireball over his head draws embers in
                Vec3d c = e.clientHandsMiddle();
                float p = Math.min(1, ticks / (float) VOLLEY_CHARGE);
                for (int i = 0; i < 2; ++i) {
                    Vec3d o = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().multiply(0.9 + p * 0.4);
                    w.addParticle(GunhaParticles.spark(EMBER, 0.06f), c.x + o.x, c.y + o.y, c.z + o.z, -o.x * 0.12,
                            -o.y * 0.12, -o.z * 0.12);
                }
                if (r.nextInt(2) == 0) {
                    w.addParticle(ParticleTypes.FLAME, c.x + r.nextGaussian() * 0.2, c.y + 0.2, c.z + r.nextGaussian() * 0.2,
                            0, 0.05, 0);
                }
            }
            case 0 -> ambient(e, w, r, rh);
            default -> {
            }
        }
    }

    /** Out of an attack: embers falling from his hands in a fight (fists aflame for a leader); his lighter otherwise. */
    private static void ambient(EntityRogueEsper e, World w, Random r, Vec3d rh) {
        if (e.isAttacking()) {
            e.clientTrick = 0;
            if (r.nextInt(e.isLeader() ? 2 : 6) == 0) {
                Vec3d h = r.nextBoolean() ? rh : e.clientHand(false);
                w.addParticle(GunhaParticles.spark(EMBER, 0.05f), h.x, h.y, h.z, r.nextGaussian() * 0.02, -0.02,
                        r.nextGaussian() * 0.02);
            }
            if (e.isLeader() && r.nextInt(3) == 0) {
                Vec3d h = r.nextBoolean() ? rh : e.clientHand(false);
                w.addParticle(ParticleTypes.SMALL_FLAME, h.x, h.y, h.z, 0, 0.02, 0);
            }
            return;
        }
        if (e.clientTrick > 0) {
            if (--e.clientTrick % 4 == 0 && e.clientTrickPose > 0.6f) {
                w.addParticle(ParticleTypes.SMALL_FLAME, rh.x, rh.y + 0.04, rh.z, 0, 0.012, 0);
            }
        } else if (r.nextInt(500) == 0 && !e.isTouchingWater()) {
            e.clientTrick = 45 + r.nextInt(30);
            w.playSound(e.getX(), e.getY() + 1.5, e.getZ(), SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.HOSTILE, 0.4f,
                    1.6f, false);
        }
    }

    @Override
    @Nullable
    public HandGlow handGlow(EntityRogueEsper e, int action, float ticks) {
        switch (action) {
            case FIREBALL -> {
                float p = MathHelper.clamp(ticks / chargeTime(e), 0, 1);
                return new HandGlow((lv3(e) ? 0.42f : 0.34f) * (0.35f + 0.65f * p), 0, 0, FLAME, CORE);
            }
            case JET -> {
                return new HandGlow(ticks >= JET_WIND ? 0.26f : 0.1f + 0.16f * ticks / JET_WIND, 0, 0, FLAME, CORE);
            }
            case VOLLEY -> {
                float p = MathHelper.clamp(ticks / VOLLEY_CHARGE, 0, 1);
                return new HandGlow(0, 0, 0.3f + 0.45f * p, FLAME, CORE);
            }
            case WALL -> {
                return ticks < 9 ? new HandGlow(0.22f, 0, 0, FLAME, CORE) : null;
            }
            case DASH -> {
                return ticks < 6 ? new HandGlow(0.2f, 0.2f, 0, FLAME, CORE) : null;
            }
            case 0 -> {
                if (e.isAttacking()) {
                    return e.isLeader() ? new HandGlow(0.12f, 0.12f, 0, FLAME, CORE) : null;
                }
                return e.clientTrick > 0 && e.clientTrickPose > 0.6f ? new HandGlow(0.055f, 0, 0, FLAME, CORE) : null;
            }
            default -> {
                return null;
            }
        }
    }

}
