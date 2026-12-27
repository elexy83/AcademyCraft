package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection.AffectInfo;
import cn.academy.ability.vanilla.vecmanip.skill.EntityAffection.Affected;
import cn.academy.mixin.FireballEntityAccessor;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * object VecDeviationContext + class VecDeviationContext of VecDeviation.scala.
 * <p>
 * World#newExplosion(..., damagesTerrain = mobGriefing) of 1.12 is a MOB explosion when mobGriefing is on, a NONE one
 * otherwise.
 */
public class VecDeviationContext extends Context<VecDeviation> {

    public static final String MSG_STOP_ENTITY = "stop_ent";
    public static final String MSG_PLAY = "playsnd";

    private final Set<Entity> visited = new HashSet<>();

    private final float tickConsumption = lerpf(13, 5, ctx.getSkillExp());
    private final float comsumption = lerpf(15, 12, ctx.getSkillExp());
    private final float overloadToKeep = lerpf(80, 50, ctx.getSkillExp());
    private float overloadKeep = 0f;

    public VecDeviationContext(PlayerEntity p) {
        super(p, VecDeviation.INSTANCE);
    }

    float reduceDamage(float dmg) {
        float consumption = Math.min(ctx.cpData.getCP(), lerpf(15, 12, ctx.getSkillExp()));

        ctx.consume(0, consumption);
        ctx.addSkillExp(dmg * 0.0006f);

        sendToClient(MSG_PLAY, player.getPos());

        return dmg * (1 - lerpf(0.4f, 0.9f, ctx.getSkillExp()));
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_madeAlive() {
        ctx.consume(overloadToKeep, 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_tick() {
        if (!ctx.consume(0, tickConsumption)) terminate();
        if (ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        // Check the entities around player, and stop them by probablity
        int range = 5;

        List<Entity> entities = WorldUtils.getEntities(player, range, t -> true);
        entities.removeAll(visited);
        IVecReflectable.skipHeld(entities); // port addition

        for (Entity entity : entities) {
            if (EntityAffection.isMarked(entity)) {
                continue;
            }
            AffectInfo info = EntityAffection.getAffectInfo(entity);
            if (info instanceof Affected affected) { // Process not-marked and affected entities
                float difficulty = affected.difficulty();
                ctx.consumeWithForce(0, comsumption);
                if (entity instanceof FireballEntity lfireball) {
                    lfireball.discard();
                    World world = world();
                    world.createExplosion(null, lfireball.getX(), lfireball.getY(), lfireball.getZ(),
                        ((FireballEntityAccessor) lfireball).ac$getExplosionPower(), true,
                        world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING) ?
                            World.ExplosionSourceType.MOB : World.ExplosionSourceType.NONE);

                    ctx.addSkillExp(0.001f * difficulty);
                    sendToClient(MSG_STOP_ENTITY, lfireball);
                } else if (entity instanceof SmallFireballEntity sfireball) {
                    sfireball.discard();

                    ctx.addSkillExp(0.001f * difficulty);
                    sendToClient(MSG_STOP_ENTITY, sfireball);
                } else {
                    if (entity instanceof PersistentProjectileEntity arrow) {
                        arrow.setDamage(0);
                    }

                    entity.setVelocity(0, 0, 0);
                    if (entity instanceof IVecReflectable r) { // port addition: a homing one stops homing in
                        r.onVecStopped(player);
                    }

                    ctx.addSkillExp(0.001f * difficulty);

                    sendToClient(MSG_STOP_ENTITY, entity);

                    EntityAffection.mark(entity);
                }
            }
        }

        visited.addAll(entities);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT, Side.SERVER})
    private void g_tick() {
        if (!isRemote() || isLocal()) {
            float normConsume = lerpf(5, 2.5f, ctx.getSkillExp());
            float normOverload = lerpf(0.5f, 0.2f, ctx.getSkillExp());
            ctx.consume(normOverload, normConsume);
        }
    }

}
