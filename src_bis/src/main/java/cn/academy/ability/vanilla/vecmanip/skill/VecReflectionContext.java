package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection.AffectInfo;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection.Affected;
import cn.academy.event.ability.ReflectEvent;
import cn.academy.mixin.FireballEntityAccessor;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.LivingAttackEvent;
import cn.lambdalib2.event.forge.LivingHurtEvent;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.AbstractWindChargeEntity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.RandUtils.ranged;
import static cn.lambdalib2.util.VecUtils.add;
import static cn.lambdalib2.util.VecUtils.entityHeadPos;
import static cn.lambdalib2.util.VecUtils.multiply;
import static cn.lambdalib2.util.VecUtils.setMotion;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * object VecReflectionContext + class VecReflectionContext of VecReflection.scala.
 * <p>
 * EntityFireball of 1.12 is ExplosiveProjectileEntity (its shootingEntity is the living owner). 1.21's fireballs no
 * longer keep the acceleration given when they're created (they accelerate along their velocity), so a reflected
 * fireball flies straight to the looked position (1.12's curved toward its random acceleration). The wind charges of
 * 1.21 (ExplosiveProjectileEntity too) are sent back as they are, not turned into small fireballs.
 * <p>
 * Fixed from the original (reported in multiplayer tests): handleAttack set _isAttacking before testing it, so an
 * attack never cost CP, gave experience nor hurt the attacker, against the description of the skill ("make your
 * opponent bear it") and the comment on the flag (it only guards against a reentrant reflection). A large fireball
 * without shooter (in 1.21 also when its ghast died) made createNewFireball fail: the reflecting player shoots it.
 */
public class VecReflectionContext extends Context<VecReflection> {

    static final String MSG_EFFECT = "effect";
    static final String MSG_REFLECT_ENTITY = "reflect_ent";

    static void reflect(Entity entity, PlayerEntity player) {
        Vec3d lookPos = Raytrace.getLookingPos(player, 20).getLeft();
        double speed = entity.getVelocity().length();
        Vec3d vel = multiply(subtract(lookPos, entityHeadPos(entity)).normalize(), speed);
        entity.setVelocity(vel.x, vel.y, vel.z);
    }

    private final Set<Entity> visited = new HashSet<>();

    private final float overloadToKeep = lerpf(350, 250, ctx.getSkillExp());
    private float overloadKeep = 0f;

    // Sometimes reflection will cause reentrant, e.g. when Guardian
    //   gives thorns damage to any of its attacks, or
    //   two players vector-reflect against each other.
    // Under these situation, we don't allow recursion of reflection.
    private boolean _isAttacking = false;

    public VecReflectionContext(PlayerEntity p) {
        super(p, VecReflection.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    void s_makeAlive() {
        MinecraftForge.EVENT_BUS.register(this);
        ctx.consume(overloadToKeep, 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER, Side.CLIENT})
    void g_terminate() {
        MinecraftForge.EVENT_BUS.unregister(this);
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    void s_tick() {
        if (ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        int range = 4;
        List<Entity> entities = WorldUtils.getEntities(player, range, t -> true);
        entities.removeAll(visited);
        IVecReflectable.skipHeld(entities); // port addition

        for (Entity entity : entities) {
            if (EntityAffection.isMarked(entity)) {
                continue;
            }
            AffectInfo info = EntityAffection.getAffectInfo(entity);
            if (info instanceof Affected affected) {
                float difficulty = affected.difficulty();
                if (entity instanceof ExplosiveProjectileEntity fireball && !(entity instanceof AbstractWindChargeEntity)) {
                    if (consumeEntity(difficulty)) {
                        createNewFireball(fireball);

                        ctx.addSkillExp(difficulty * 0.0008f);
                        sendToClient(MSG_REFLECT_ENTITY, entity);
                    }
                } else {
                    if (consumeEntity(difficulty)) {
                        reflect(entity, player);

                        EntityAffection.mark(entity);
                        if (entity instanceof IVecReflectable r) { // port addition
                            r.onVecReflected(player);
                        }

                        ctx.addSkillExp(difficulty * 0.0008f);
                        sendToClient(MSG_REFLECT_ENTITY, entity);
                    }
                }
            }
        }

        visited.addAll(entities);

        if (!consumeNormal())
            terminate();
    }

    private boolean createNewFireball(ExplosiveProjectileEntity source) {
        source.discard();

        LivingEntity shootingEntity = source.getOwner() instanceof LivingEntity living ? living : null;
        ExplosiveProjectileEntity fireball;

        if (source instanceof FireballEntity l) {
            // Port fix: without shooter (1.21 also forgets a dead one), the reflecting player shoots it
            LivingEntity shooter = shootingEntity != null ? shootingEntity : player;
            fireball = new FireballEntity(world(), shooter,
                new Vec3d(shooter.getX(), shooter.getY(), shooter.getZ()),
                ((FireballEntityAccessor) l).ac$getExplosionPower());
        } else {
            if (shootingEntity == null) {
                fireball = new SmallFireballEntity(world(), source.getX(), source.getY(), source.getZ(),
                    new Vec3d(source.getX(), source.getY(), source.getZ()));
            } else {
                fireball = new SmallFireballEntity(world(), shootingEntity,
                    new Vec3d(shootingEntity.getX(), shootingEntity.getY(), shootingEntity.getZ()));
            }
        }

        fireball.setPosition(source.getX(), source.getY(), source.getZ());
        Vec3d lookPos = Raytrace.getLookingPos(player, 20).getLeft();
        double speed = source.getVelocity().length();
        Vec3d vel = multiply(subtract(lookPos, entityHeadPos(source)).normalize(), speed);
        setMotion(fireball, vel);
        EntityAffection.mark(fireball);
        return world().spawnEntity(fireball);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void c_tick() {
        if (!consumeNormal())
            terminate();
    }

    @SubscribeEvent
    public void onReflect(ReflectEvent evt) {
        if (evt.target.equals(player)) {
            evt.setCanceled(true);

            Vec3d dpos = subtract(entityHeadPos(evt.player), entityHeadPos(player));
            sendToClient(MSG_EFFECT, add(add(player.getPos(), new Vec3d(0, ranged(0.4, 1.3), 0)), multiply(dpos.normalize(), 0.5)));
        }
    }

    /**
     * Note: Canceling the damage event in `LivingHurtEvent` still causes knockback, so there needs
     *  to be one more pre testing.
     */
    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent evt) {
        // Port addition: Dark Matter's Unknown Matter goes through the reflection (not the light of Sunlight Prism)
        if (cn.academy.ability.vanilla.darkmatter.DarkMatterHelper.piercesReflection(evt.getSource())) {
            return;
        }
        if (evt.getEntityLiving().equals(player)) {
            AttackResult r = handleAttack(evt.getSource(), evt.getAmount(), true);
            if (r.performed()) {
                handleAttack(evt.getSource(), evt.getAmount(), false);
                evt.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent evt) {
        if (cn.academy.ability.vanilla.darkmatter.DarkMatterHelper.piercesReflection(evt.getSource())) {
            return;
        }
        if (evt.getEntityLiving().equals(player) && evt.getAmount() <= 9999) {
            float dmg = handleAttack(evt.getSource(), evt.getAmount(), false).dmg();
            evt.setAmount(dmg);
            if (dmg <= 0) {
                evt.setCanceled(true);
            }
        }
    }

    /** (Whether action had been really performed, processed damage) */
    private record AttackResult(boolean performed, float dmg) {}

    /**
     * @param passby If passby=true, and this isn't a complete absorb, the action will not perform. Else it will.
     * @return (Whether action had been really performed, processed damage)
     */
    private AttackResult handleAttack(DamageSource dmgSource, float dmg, boolean passby) {
        float reflectDamage = lerpf(0.6f, 1.2f, ctx.getSkillExp()) * dmg;
        if (!passby) { // Perform the action.
            // Port fix: the original set the flag before testing it, so this was never done (see the class comment)
            if (!_isAttacking) {
                _isAttacking = true;
                try {
                    consumeDamage(dmg);
                    ctx.addSkillExp(dmg * 0.0004f);

                    Entity sourceEntity = dmgSource.getSource();
                    if (sourceEntity != null && sourceEntity != player) {
                        ctx.attack(sourceEntity, reflectDamage);

                        if (!SideUtils.isClient())
                            sendToClient(MSG_EFFECT, sourceEntity.getPos());
                    }
                } finally {
                    _isAttacking = false;
                }
            }

            return new AttackResult(true, dmg - reflectDamage);
        } else {
            return new AttackResult(reflectDamage >= 1, dmg - reflectDamage);
        }
    }

    private boolean consumeEntity(float difficulty) {
        return ctx.consume(0, difficulty * lerpf(300, 160, ctx.getSkillExp()));
    }

    private void consumeDamage(float damage) {
        ctx.consumeWithForce(0, lerpf(20, 15, ctx.getSkillExp()) * damage);
    }

    private boolean consumeNormal() {
        return ctx.consume(0, lerpf(15, 11, ctx.getSkillExp()));
    }

}
