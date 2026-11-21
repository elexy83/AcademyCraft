package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.teleporter.util.TPSkillHelper;
import cn.academy.datapart.CPData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class MTContext of MarkTeleport.scala.
 */
public class MTContext extends Context<MarkTeleport> {

    public static final String MSG_EXECUTE = "execute";
    public static final String MSG_SOUND = "sound";

    private final double MINIMUM_VALID_DISTANCE = 3.0;

    private int ticks = 0;
    private final float exp = ctx.getSkillExp();

    public MTContext(PlayerEntity p) {
        super(p, MarkTeleport.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onKeyUp() {
        sendToServer(MSG_EXECUTE);
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onKeyAbort() {
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_tick() {
        ticks += 1;
    }

    @Listener(channel=MSG_EXECUTE, side={Side.SERVER})
    private void s_execute() {
        Vec3d dest = getDest(player, ticks);
        float distance = (float) dest.distanceTo(new Vec3d(player.getX(), player.getY(), player.getZ()));
        if(distance < MINIMUM_VALID_DISTANCE) {
            // TODO: Play abort sound
        } else {
            sendToClient(MSG_SOUND);

            float overload = lerpf(40, 20, exp);
            ctx.consumeWithForce(overload, distance * getCPB(exp));

            if(player.hasVehicle())
                player.stopRiding();
            player.requestTeleport(dest.x, dest.y, dest.z); // setPositionAndUpdate

            float expincr = 0.00018f * distance;
            ctx.addSkillExp(expincr);
            player.fallDistance = 0;

            ctx.setCooldown((int) lerpf(30, 0, exp));
            TPSkillHelper.incrTPCount(player);
        }

        terminate();
    }

    public double getMaxDist(float exp, float cp, int ticks) {
        double max = lerpf(25, 60, exp);
        double cplim = cp / getCPB(exp);

        return Math.min((ticks + 1) * 2, Math.min(max, cplim));
    }

    /**
     * @return Consumption per block
     */
    public float getCPB(float exp) {
        return lerpf(12, 4, exp);
    }

    public Vec3d getDest(PlayerEntity player, int ticks) {
        CPData cpData = CPData.get(player);
        double dist = getMaxDist(ctx.getSkillExp(), cpData.getCP(), ticks);

        RayTraceResult mop = Raytrace.traceLiving(player, dist);

        double x = .0;
        double y = .0;
        double z = .0;

        if(mop.typeOfHit != RayTraceResult.Type.MISS) {
            x = mop.hitVec.x;
            y = mop.hitVec.y;
            z = mop.hitVec.z;
            if(mop.typeOfHit == RayTraceResult.Type.BLOCK) {
                switch (mop.sideHit) {
                    case DOWN:
                        y -= 1.0;
                        break;
                    case UP:
                        y += 1.8;
                        break;
                    case NORTH:
                        z -= .6;
                        y = mop.getBlockPos().getY() + 1.7;
                        break;
                    case SOUTH:
                        z += .6;
                        y = mop.getBlockPos().getY() + 1.7;
                        break;
                    case WEST:
                        x -= .6;
                        y = mop.getBlockPos().getY() + 1.7;
                        break;
                    case EAST:
                        x += .6;
                        y = mop.getBlockPos().getY() + 1.7;
                        break;
                }
                // check head
                if(mop.sideHit.getId() > 1) {
                    int hx = (int) x;
                    int hy = (int) (y + 1);
                    int hz = (int) z;
                    if(!player.getWorld().isAir(new BlockPos(hx, hy, hz))) y -= 1.25;
                }
            } else y += mop.entityHit.getStandingEyeHeight();
        } else {
            // getPositionEyes(1) / getLookVec of 1.12
            Vec3d mo = VecUtils.add(player.getCameraPosVec(1f), VecUtils.multiply(player.getRotationVector(), dist));
            x = mo.x;
            y = mo.y;
            z = mo.z;
        }

        return new Vec3d(x, y, z);
    }

}
