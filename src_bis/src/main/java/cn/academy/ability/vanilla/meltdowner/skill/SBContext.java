package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
import cn.academy.entity.EntityMdBall;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class SBContext of ScatterBomb.scala.
 */
public class SBContext extends Context<ScatterBomb> {

    private float getDamage(float exp) {
        return lerpf(5, 9, exp);
    }

    private final List<EntityMdBall> balls = new ArrayList<>();
    private final Predicate<Entity> basicSelector = EntitySelectors.everything();
    private final int MAX_TICKS = 80;
    private final int MOD = 10;
    private final double RAY_RANGE = 15;
    private int ticks = 0;
    private final float exp = ctx.getSkillExp();

    private float overloadKeep = 0f;

    public SBContext(PlayerEntity p) {
        super(p, ScatterBomb.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onKeyUp() {
        terminate();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        terminate();
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_onStart() {
        float overload = lerpf(80, 60, exp);
        ctx.consume(overload, 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        ticks += 1;

        if (ticks <= 80) {
            if (ticks >= 20 && ticks % MOD == 0) {
                EntityMdBall ball = new EntityMdBall(player);
                world().spawnEntity(ball);
                balls.add(ball);
            }
            float cp = lerpf(3, 6, exp);
            if (!ctx.consume(0, cp)) terminate();
        }
        if (ticks == 200) {
            player.damage(world().getDamageSources().playerAttack(player), 6);
            terminate();
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER})
    private void s_onEnd() {
        int autoCount = exp > 0.5 ? (int) ((float) balls.size() * exp) : 0;
        List<Entity> autoTarget = exp > 0.5 ?
            WorldUtils.getEntities(player, 5, EntitySelectors.exclude(player).and(t -> t instanceof MobEntity)) :
            new ArrayList<>();

        for (EntityMdBall ball : balls) {
            Vec3d dest = newDest();
            if (autoCount > 0 && !autoTarget.isEmpty()) {
                Entity target = autoTarget.get(RandUtils.nextInt(autoTarget.size()));
                dest = new Vec3d(target.getX(), target.getY() + target.getStandingEyeHeight(), target.getZ());
                autoCount -= 1;
            }

            RayTraceResult traceResult = Raytrace.perform(world(), new Vec3d(ball.getX(), ball.getY() + ball.getStandingEyeHeight(), ball.getZ()),
                dest, basicSelector.and(EntitySelectors.exclude(player)));
            if (traceResult != null && traceResult.entityHit != null) {
                traceResult.entityHit.timeUntilRegen = -1;
                MDDamageHelper.attack(ctx, traceResult.entityHit, getDamage(exp));
            }
            NetworkMessage.sendToAllAround(
                TargetPoints.convert(player, 25),
                SBNetDelegate.INSTANCE,
                SBNetDelegate.MSG_EFFECT,
                ball.getCameraPosVec(1F),
                dest
            );
            ball.discard();
        }
        ctx.addSkillExp(0.001f * balls.size());
    }

    private Vec3d newDest() {
        Vec3d begin = VecUtils.lookingPos(player, RAY_RANGE);
        // rotatePitch / rotateYaw of 1.12
        Vec3d look = player.getRotationVector()
            .rotateX(MathUtils.toRadians((RandUtils.nextFloat() - 0.5F) * 25))
            .rotateY(MathUtils.toRadians((RandUtils.nextFloat() - 0.5F) * 25));

        return begin.add(look.multiply(RAY_RANGE));
    }

}
