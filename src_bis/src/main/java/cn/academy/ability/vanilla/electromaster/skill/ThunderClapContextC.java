package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.entity.EntityRippleMark;
import cn.academy.entity.EntitySurroundArc;
import cn.academy.entity.EntitySurroundArc.ArcType;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ThunderClapContext.*;

/** Client only. */
@RegClientContext(ThunderClapContext.class)
public class ThunderClapContextC extends ClientContext {

    EntitySurroundArc surroundArc = null;
    EntityRippleMark mark = null;
    int ticks = 0;
    double hitX = 0d, hitY = 0d, hitZ = 0d;
    boolean canTicking = false;

    public ThunderClapContextC(ThunderClapContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT_START, side={Side.CLIENT})
    private void c_spawnEffect() {
        canTicking = true;
        surroundArc = new EntitySurroundArc(player).setArcType(ArcType.BOLD);
        player.getWorld().spawnEntity(surroundArc);

        if(isLocal()) {
            mark = new EntityRippleMark(player.getWorld());

            player.getWorld().spawnEntity(mark);
            mark.color.set(204, 204, 204, 179);
            mark.setPosition(hitX, hitY, hitZ);
        }
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_updateEffect() {
        if(canTicking) {
            final double DISTANCE = 40.0;
            RayTraceResult pos = Raytrace.traceLiving(player, 40.0, EntitySelectors.nothing());
            if (pos != null) {
                hitX = pos.hitVec.x;
                hitY = pos.hitVec.y;
                hitZ = pos.hitVec.z;
            } else {
                Vec3d mo = VecUtils.lookingPos(player, DISTANCE);
                hitX = mo.z; // (sic)
                hitY = mo.y;
                hitZ = mo.z;
            }

            ticks += 1;
            if (isLocal()) {
                final float max = 0.1f;
                final float min = 0.001f;
                player.getAbilities().setWalkSpeed(Math.max(min, max - (max - min) / 60 * ticks));
                if (mark != null) mark.setPosition(hitX, hitY, hitZ);
            }
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_terminated() {
        canTicking = false;
        player.getAbilities().setWalkSpeed(0.1f);
        if(surroundArc != null)
            surroundArc.executeAfter(target -> target.discard(), 10);

        if(isLocal() && mark != null) {
            mark.discard();
        }
    }

}
