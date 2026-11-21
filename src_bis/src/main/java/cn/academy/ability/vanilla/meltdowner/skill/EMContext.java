package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
import cn.academy.entity.EntityMdBall;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.RandUtils.nextInt;

/**
 * class EMContext of ElectronMissile.scala.
 * <p>
 * Kept from the original: MathUtils.clampi(700, 400, exp) always gives a cooldown of 700.
 */
public class EMContext extends Context<ElectronMissile> {

    public static final String MSG_EFFECT_SPAWN = "effect_spawn";
    public static final String MSG_EFFECT_UPDATE = "effect_update";

    private final int MAX_HOLD = 5;

    private LinkedList<EntityMdBall> active;
    private int ticks = 0;

    private final float exp = ctx.getSkillExp();

    private final float consumption = lerpf(12, 5, exp);
    private final float overload_attacked = lerpf(9, 4, exp);
    private final float consumption_attacked = lerpf(60, 25, exp);
    private final int overload_keep = 200;

    private float overloadKeep = 0f;

    public EMContext(PlayerEntity p) {
        super(p, ElectronMissile.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onEnd() {
        terminate();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        terminate();
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_madeAlive() {
        ctx.consume(overload_keep, 0);
        overloadKeep = ctx.cpData.getOverload();
        active = new LinkedList<>();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        if (!ctx.consume(0, consumption)) terminate();
        else {
            int timeLimit = (int) lerpf(80, 200, exp);
            if (ticks <= timeLimit) {
                if (ticks % 10 == 0) if (active.size() < MAX_HOLD) {
                    EntityMdBall ball = new EntityMdBall(player);
                    player.getWorld().spawnEntity(ball);
                    active.add(ball);
                }
                if (ticks != 0 && ticks % 8 == 0) {
                    float range = lerpf(5, 13, exp);
                    List<Entity> list = WorldUtils.getEntities(
                        player, range,
                        EntitySelectors.exclude(player).and(EntitySelectors.living())
                    );
                    if (!active.isEmpty() && !list.isEmpty() && ctx.consume(overload_attacked, consumption_attacked)) {
                        double min = Double.MAX_VALUE;
                        Entity result = null;
                        for (Entity e : list) {
                            double dist = e.squaredDistanceTo(player);
                            if (dist < min) {
                                min = dist;
                                result = e;
                            }
                        }
                        // Find a random ball and destroy it
                        int index = 1 + nextInt(active.size());
                        Iterator<EntityMdBall> iter = active.iterator();
                        EntityMdBall ball = null;
                        while (index-- > 0) ball = iter.next();
                        iter.remove();
                        // client action
                        sendToClient(MSG_EFFECT_SPAWN, VecUtils.entityPos(ball), VecUtils.add(VecUtils.entityPos(result),
                            new Vec3d(0, result.getStandingEyeHeight(), 0)));
                        // server action
                        result.timeUntilRegen = -1;
                        float damage = lerpf(10, 18, exp);
                        MDDamageHelper.attack(ctx, result, damage);
                        ctx.addSkillExp(0.001f);
                        ball.discard();
                    }
                }
            } else {
                // ticks > timeLimit
                terminate();
            }
            sendToClient(MSG_EFFECT_UPDATE);
            ticks += 1;
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER})
    private void s_onEnd() {
        int cooldown = MathUtils.clampi(700, 400, (int) exp);
        ctx.setCooldown(cooldown);

        for (EntityMdBall ball : active) {
            ball.discard();
        }
    }

}
