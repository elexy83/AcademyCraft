package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import static cn.lambdalib2.util.MathUtils.clampf;
import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class BloodRetroContext of BloodRetrograde.scala.
 */
public class BloodRetroContext extends Context<BloodRetrograde> {

    static final String MSG_PERFORM = "perform";

    int tick = 0;

    private final float damage = lerpf(30, 60, ctx.getSkillExp());

    public BloodRetroContext(PlayerEntity p) {
        super(p, BloodRetrograde.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        RayTraceResult trace = Raytrace.traceLiving(player, 2);
        if (trace.typeOfHit == RayTraceResult.Type.ENTITY) {
            sendToServer(MSG_PERFORM, (LivingEntity) trace.entityHit);
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform(LivingEntity targ) {
        if (consume()) {
            ctx.setCooldown((int) lerpf(90, 40, ctx.getSkillExp()));
            sendToClient(MSG_PERFORM, targ);
            ctx.attack(targ, damage);
            ctx.addSkillExp(0.002f);
        }
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void l_tick() {
        if (isLocal()) {
            tick += 1;
            player.getAbilities().setWalkSpeed(lerpf(0.1f, 0.007f, clampf(0, 1, tick / 20.0f)));
            if (tick >= 30.0f) {
                l_keyUp();
            }
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    void l_terminate() {
        if (isLocal()) {
            player.getAbilities().setWalkSpeed(0.1f);
        }
    }

    private boolean consume() {
        float overload = lerpf(55, 40, ctx.getSkillExp());
        float consumption = lerpf(280, 350, ctx.getSkillExp());
        return ctx.consume(overload, consumption);
    }

}
