package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ThunderClap.*;
import static cn.lambdalib2.util.MathUtils.*;

public class ThunderClapContext extends Context<ThunderClap> {

    public static final String MSG_START = "start";
    public static final String MSG_END = "end";
    public static final String MSG_EFFECT_START = "effect_start";

    public final float exp = ctx.getSkillExp();
    public int ticks = 0;
    public double hitX = 0d, hitY = 0d, hitZ = 0d;

    public ThunderClapContext(PlayerEntity p) {
        super(p, ThunderClap.INSTANCE);
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_onKeyDown() {
        sendToServer(MSG_START);
    }

    @Listener(channel=MSG_START, side={Side.SERVER})
    private void s_onStart() {
        sendToClient(MSG_EFFECT_START);

        float overload = lerpf(390, 252, exp);
        ctx.consume(overload, 0);
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        final double DISTANCE = 40.0;
        RayTraceResult pos = Raytrace.traceLiving(player, 40.0, EntitySelectors.nothing());
        if(pos != null) {
            hitX = pos.hitVec.x;
            hitY = pos.hitVec.y;
            hitZ = pos.hitVec.z;
        } else {
            Vec3d mo = VecUtils.lookingPos(player, DISTANCE);
            hitX = mo.x;
            hitY = mo.y;
            hitZ = mo.z;
        }

        ticks += 1;

        float consumption = lerpf(18, 25, exp);
        if((ticks <= MIN_TICKS && !ctx.consume(0, consumption)) || ticks >= MAX_TICKS)
            sendToSelf(MSG_END);
    }

    @Listener(channel=MSG_END, side={Side.SERVER})
    private void s_onEnd() {
        if(ticks < MIN_TICKS) {
            terminate();
            return;
        }

        // new EntityLightningBolt(world, x, y, z, effectOnly = true) + addWeatherEffect
        LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(player.getWorld());
        if (lightning != null) {
            lightning.refreshPositionAfterTeleport(hitX, hitY, hitZ);
            lightning.setCosmetic(true);
            player.getWorld().spawnEntity(lightning);
        }
        ctx.attackRange(hitX, hitY, hitZ, ThunderClap.getRange(exp), getDamage(exp, ticks), EntitySelectors.exclude(player));

        ctx.setCooldown(getCooldown(exp, ticks));
        ctx.addSkillExp(0.003f);
        terminate();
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
