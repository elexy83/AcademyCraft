package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.MagMovement.*;
import static cn.lambdalib2.util.MathUtils.*;

public class MovementContext extends Context<MagMovement> {

    public static final String MSG_EFFECT_START = "effect_start";
    public static final String MSG_EFFECT_UPDATE = "effect_update";

    private boolean canSpawnEffect = false;

    private double mox = 0d, moy = 0d, moz = 0d;
    private final double sx = player.getX();
    private final double sy = player.getY();
    private final double sz = player.getZ();
    private Target target = null;

    private final float exp = ctx.getSkillExp();
    private final float cp = lerpf(15, 8, exp);
    private final float overload = lerpf(60, 30, exp);

    private float overloadKeep = 0f;

    private final double velocity = 1d;
    private float getExpIncr(double distance) { return Math.max(0.005f, 0.0011f * (float) distance); }
    private double tryAdjust(double from, double to) {
        double d = to - from;
        if(Math.abs(d) < ACCEL) return to;
        return d > 0 ? from + ACCEL : from - ACCEL;
    }

    public MovementContext(PlayerEntity p) {
        super(p, MagMovement.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER, Side.CLIENT})
    private void g_onStart() {
        ctx.consume(overload, 0);
        overloadKeep = ctx.cpData.getOverload();
        AbilityData aData = AbilityData.get(player);
        RayTraceResult result = Raytrace.traceLiving(player, getMaxDistance(aData));
        if(result.typeOfHit != RayTraceResult.Type.MISS) {
            target = toTarget(aData, player.getWorld(), result);
            if(target == null) {
                terminate();
            } else {
                canSpawnEffect = true;
            }
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_EFFECT_START, side={Side.SERVER})
    private void s_onEffectStart() {
        sendToClient(MSG_EFFECT_START);
    }

    @Listener(channel=MSG_EFFECT_UPDATE, side={Side.SERVER})
    private void s_onEffectStart(Vec3d vec3d) {
        sendToClient(MSG_EFFECT_UPDATE, vec3d);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_onTick() {
        if(ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        if(canSpawnEffect) {
            sendToServer(MSG_EFFECT_START);
            canSpawnEffect = false;
        }
        if(target != null) {
            target.tick();
            sendToServer(MSG_EFFECT_UPDATE, new Vec3d(target.x, target.y, target.z));
            double dx = target.x - player.getX();
            double dy = target.y - player.getY();
            double dz = target.z - player.getZ();

            Vec3d motion = player.getVelocity();
            double lastMo = MathUtils.lengthSq(motion.x, motion.y, motion.z);
            if (Math.abs(MathUtils.lengthSq(mox, moy, moz) - lastMo) > 0.5) {
                mox = motion.x;
                moy = motion.y;
                moz = motion.z;
            }

            double mod = Math.sqrt(dx * dx + dy * dy + dz * dz) / velocity;

            dx /= mod;
            dy /= mod;
            dz /= mod;

            double motionX = tryAdjust(mox, dx);
            mox = tryAdjust(mox, dx);
            double motionY = tryAdjust(moy, dy);
            moy = tryAdjust(moy, dy);
            double motionZ = tryAdjust(moz, dz);
            moz = tryAdjust(moz, dz);
            player.setVelocity(motionX, motionY, motionZ);
        }
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if((target != null && !target.alive()) || !ctx.consume(0, cp)) terminate();
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER})
    private void s_onEnd() {
        double traveledDistance = MathUtils.distance(sx, sy, sz, player.getX(), player.getY(), player.getZ());
        ctx.addSkillExp(getExpIncr(traveledDistance));

        player.fallDistance = 0.0f;
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onEnd() {
        terminate();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        terminate();
    }

}
