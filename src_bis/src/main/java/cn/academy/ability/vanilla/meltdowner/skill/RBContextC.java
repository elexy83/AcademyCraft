package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.entity.EntityBarrageRayPre;
import cn.academy.entity.EntityMdRayBarrage;
import cn.academy.entity.EntitySilbarn;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;

import static cn.academy.ability.vanilla.meltdowner.skill.RBContext.*;

/**
 * class RBContextC of RayBarrage.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(RBContext.class)
public class RBContextC extends ClientContext {

    public RBContextC(RBContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT_PRERAY, side={Side.CLIENT})
    private void c_spawnPreRay(double x0, double y0, double z0, double x1, double y1, double z1, boolean hit) {
        EntityBarrageRayPre raySmall = new EntityBarrageRayPre(player.getWorld(), hit);
        raySmall.setFromTo(x0, y0 + 1.6, z0, x1, y1, z1);
        player.getWorld().spawnEntity(raySmall);
    }

    @Listener(channel=MSG_EFFECT_BARRAGE, side={Side.CLIENT})
    private void c_spawnBarrage(EntitySilbarn silbarn) {
        player.getWorld().spawnEntity(new EntityMdRayBarrage(player.getWorld(),
            silbarn.getX(), silbarn.getY(), silbarn.getZ(), player.getYaw(), player.getPitch()));
    }

}
