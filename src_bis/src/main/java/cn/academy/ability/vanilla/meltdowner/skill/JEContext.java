package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class JEContext of JetEngine.scala.
 */
public class JEContext extends Context<JetEngine> {

    public static final String MSG_TRIGGER = "trigger";
    public static final String MSG_MARK_END = "mark_end";

    private final float exp = ctx.getSkillExp();
    private final float consumption = lerpf(170, 140, exp);
    private final float overload = lerpf(60, 50, exp);

    public JEContext(PlayerEntity p) {
        super(p, JetEngine.INSTANCE);
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(!ctx.canConsumeCP(consumption)) terminate();
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onKeyUp() {
        sendToServer(MSG_MARK_END);
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onKeyAbort() {
        sendToSelf(MSG_MARK_END);
        terminate();
    }

    @Listener(channel=MSG_MARK_END, side={Side.SERVER})
    private void s_onEnd() {
        if(ctx.consume(consumption, overload)) {
            sendToClient(MSG_MARK_END);
            sendToSelf(MSG_TRIGGER, getDest());
            ctx.addSkillExp(.004f);
            ctx.setCooldown((int) lerpf(60, 30, exp));
        } else {
            sendToClient(MSG_MARK_END);
            terminate();
        }
    }

    private Vec3d getDest() {
        return Raytrace.getLookingPos(player, 12, EntitySelectors.nothing()).getLeft();
    }

    //TRIGGER
    private final float TIME = 8;
    private final float LIFETIME = 15;
    private Vec3d target;
    private int ticks = 0;
    private boolean isTriggering = false;

    private Vec3d start;
    private Vec3d velocity;

    @Listener(channel=MSG_TRIGGER, side={Side.SERVER})
    private void s_triggerStart(Vec3d _target) {
        target = _target;
        isTriggering = true;

        sendToClient(MSG_TRIGGER, target);
    }

    @Listener(channel=MSG_TRIGGER, side={Side.CLIENT})
    private void c_triggerStart(Vec3d _target) {
        if(isLocal()) {
            isTriggering = true;
            target = _target;

            start = player.getPos();
            velocity = VecUtils.multiply(VecUtils.subtract(target, start), 1.0 / TIME);
        }
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_triggerTick() {
        if(isTriggering) {
            // lastTickPos of 1.12
            RayTraceResult pos = Raytrace.perform(world(),
                new Vec3d(player.lastRenderX, player.lastRenderY, player.lastRenderZ),
                new Vec3d(player.getX(), player.getY(), player.getZ()), EntitySelectors.exclude(player).and(EntitySelectors.living()));
            if(player.getVehicle() != null) player.stopRiding();
            if (pos != null && pos.entityHit != null) MDDamageHelper.attack(ctx, pos.entityHit, lerpf(7, 20, exp));
        }
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_triggerTick() {
        if(isLocal() && isTriggering) {
            if (ticks >= LIFETIME)
                terminate();
            ticks += 1;
            Vec3d pos = VecUtils.lerp(start, target, ticks / TIME);
            player.setPosition(pos.x, pos.y, pos.z);
            player.setVelocity(velocity.x, velocity.y, velocity.z);
            player.fallDistance = 0.0f;
        }
    }

}
