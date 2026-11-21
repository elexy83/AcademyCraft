package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.context.IConsumptionProvider;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.BlockSelectors;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import static cn.lambdalib2.util.MathUtils.clampd;
import static cn.lambdalib2.util.MathUtils.lerp;
import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * object VecAccelContext + class VecAccelContext of VecAccel.scala.
 */
public class VecAccelContext extends Context<VecAccel> implements IConsumptionProvider {

    public static final String MSG_PERFORM = "perform";

    public static final double MAX_VELOCITY = 2.5;
    public static final int MAX_CHARGE = 20;
    public static final double PLAYER_ACCEL = -0.08;
    public static final double DAMPING = 0.9;
    public static final double LN_A = Math.log(DAMPING);

    int ticker = 0;

    public boolean canPerform = true;

    private final float consumption = lerpf(120, 80, ctx.getSkillExp());

    private final boolean ignoreGroundChecking = ctx.getSkillExp() > 0.5f;

    public VecAccelContext(PlayerEntity p) {
        super(p, VecAccel.INSTANCE);
    }

    @Override
    public float getConsumptionHint() {
        return consumption;
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        l_perform();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    void l_keyAbort() {
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void l_tickHandler() {
        if (isLocal()) {
            ticker += 1;

            updateCanPerform();
        }
    }

    void l_perform() {
        if (canPerform && consume()) {
            VecUtils.setMotion(player, initSpeed());
            // Kept from the original: getLowestRidingEntity (getRootVehicle) is never null, the player isn't dismounted
            if (player.getRootVehicle() == null) {
                player.stopRiding();
            }
            ctx.setCooldown((int) lerpf(80, 50, ctx.getSkillExp()));

            sendToServer(MSG_PERFORM);
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform() {
        consume();
        player.fallDistance = 0;
        ctx.addSkillExp(0.002f);

        sendToClient(MSG_PERFORM);
        terminate();
    }

    public Vec3d initSpeed() {
        return initSpeed(0.0f);
    }

    public Vec3d initSpeed(float partialTicks) {
        Vec3d look = new EntityLook(
            MathUtils.lerpf(player.prevYaw, player.getYaw(), partialTicks),
            MathUtils.lerpf(player.prevPitch, player.getPitch(), partialTicks) - 10).toVec3();
        return VecUtils.multiply(look, speed());
    }

    private double speed() {
        double prog = lerp(0.4, 1, clampd(0, 1, (double) ticker / MAX_CHARGE));
        return Math.sin(prog) * MAX_VELOCITY;
    }

    private boolean consume() {
        float cp = consumption;
        float overload = lerpf(30, 15, ctx.getSkillExp());

        return ctx.consume(overload, cp);
    }

    private void updateCanPerform() {
        canPerform = ignoreGroundChecking || checkGround();
    }

    private boolean checkGround() {
        Vec3d p0 = player.getPos();
        Vec3d p1 = new Vec3d(p0.x, p0.y - 2, p0.z);

        RayTraceResult traceResult = Raytrace.perform(world(), p0, p1, EntitySelectors.nothing(), BlockSelectors.filNothing);
        return traceResult != null && traceResult.typeOfHit == RayTraceResult.Type.BLOCK;
    }

}
