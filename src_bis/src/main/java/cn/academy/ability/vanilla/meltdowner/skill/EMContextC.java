package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.client.render.util.ACRenderingHelper;
import cn.academy.entity.EntityMdRaySmall;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.meltdowner.skill.EMContext.*;
import static cn.lambdalib2.util.RandUtils.rangei;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class EMContextC of ElectronMissile.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(EMContext.class)
public class EMContextC extends ClientContext {

    public EMContextC(EMContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT_UPDATE, side={Side.CLIENT})
    private void c_updateEffect() {
        int count = rangei(1, 3);
        while (count-- > 0) {
            double r = ranged(0.5, 1);
            double theta = ranged(0, Math.PI * 2);
            double h = ranged(-1.2, 0);
            Vec3d pos = VecUtils.add(new Vec3d(player.getX(), player.getY() + ACRenderingHelper.getHeightFix(player),
                player.getZ()), new Vec3d(r * Math.sin(theta), h, r * Math.cos(theta)));
            Vec3d vel = new Vec3d(ranged(-.02, .02), ranged(.01, .05), ranged(-.02, .02));
            player.getWorld().spawnEntity(MdParticleFactory.INSTANCE.next(player.getWorld(), pos, vel));
        }
    }

    @Listener(channel=MSG_EFFECT_SPAWN, side={Side.CLIENT})
    private void c_spawnRay(Vec3d from, Vec3d to) {
        EntityMdRaySmall ray = new EntityMdRaySmall(world());
        ray.setFromTo(from, to);
        world().spawnEntity(ray);
    }

}
