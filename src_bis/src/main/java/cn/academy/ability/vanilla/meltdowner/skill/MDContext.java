package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
import cn.academy.util.RangedRayDamage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class MDContext of Meltdowner.scala.
 * <p>
 * Kept from the original: the length of the ray is min(30, squared distance of the reflector).
 */
public class MDContext extends Context<Meltdowner> {

    public static final String MSG_PERFORM = "perform";
    public static final String MSG_REFLECTED = "reflect";
    public static final int TICKS_MIN = 20;
    public static final int TICKS_MAX = 40;
    public static final int TICKS_TOLE = 100;

    private int ticks = 0;
    private final float exp = ctx.getSkillExp();
    private final float tickConsumption = lerpf(10, 15, exp);

    private float overloadKeep = 0f;

    public MDContext(PlayerEntity player) {
        super(player, Meltdowner.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_madeAlive() {
        float overload = lerpf(200, 170, exp);
        ctx.consume(overload, 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_keyUp() {
        if(ticks >= MDContext.TICKS_MIN) sendToServer(MSG_PERFORM);
        else terminate();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_keyAbort() {
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT, Side.SERVER})
    private void g_tick() {
        ticks += 1;
        if(!isRemote()) {
            if(ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
            if(!ctx.consume(0, tickConsumption) || ticks > MDContext.TICKS_TOLE) terminate();
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    private void s_perform() {
        int ct = toChargeTicks();
        double[] length = { 30 }; // for lambda mod
        RangedRayDamage rrd = new RangedRayDamage.Reflectible(ctx, lerpf(2, 3, exp), getEnergy(ct), reflector -> {
            length[0] = Math.min(length[0], reflector.squaredDistanceTo(ctx.player));

            s_reflected(reflector);
            sendToClient(MSG_REFLECTED, reflector);
        });
        rrd.startDamage = getDamage(ct);
        rrd.perform();
        ctx.addSkillExp(getExpIncr(ct));
        ctx.setCooldown(getCooldown(ct));
        sendToClient(MSG_PERFORM, ct, length[0]);
        terminate();
    }

    private void s_reflected(net.minecraft.entity.Entity reflector) {
        RayTraceResult result = Raytrace.traceLiving(reflector, 10);
        if(result != null && (result.typeOfHit == RayTraceResult.Type.ENTITY)) ctx.attack(result.entityHit, 0.5f * lerpf(20, 50, exp));
    }

    private float timeRate(int ct) {
        return MathUtils.lerpf(0.8f, 1.2f, (ct - 20.0f) / 20.0f);
    }

    private float getEnergy(int ct) {
        return timeRate(ct) * MathUtils.lerpf(300, 700, exp);
    }

    private float getDamage(int ct) {
        return timeRate(ct) * MathUtils.lerpf(18, 50, exp);
    }

    private int getCooldown(int ct) {
        return (int) (timeRate(ct) * 20 * MathUtils.lerpf(15, 7, exp));
    }

    private float getExpIncr(int ct) {
        return timeRate(ct) * 0.002f;
    }

    private int toChargeTicks() {
        return Math.min(ticks, MDContext.TICKS_MAX);
    }

}
