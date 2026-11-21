package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.meltdowner.skill.MRContext.MSG_PARTICLES;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class MRContextC of MineRaysBase.scala (client only).
 */
public abstract class MRContextC extends ClientContext {

    private FollowEntitySound loopSound;
    private Entity ray;

    public MRContextC(MRContext par) {
        super(par);
    }

    protected abstract Entity createRay();

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void c_start() {
        ray = createRay();
        world().spawnEntity(ray);
        loopSound = new FollowEntitySound(player, "md.mine_loop", SoundCategory.PLAYERS).setLoop().setVolume(0.3f);
        ACSounds.playClient(loopSound);
        ACSounds.playClient(player, "md.mine_" + ((MineRaysBase) skill).postfix + "_startup", SoundCategory.AMBIENT, 0.4f);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_update() {}

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_end() {
        ray.discard();
        loopSound.stop();
    }

    @Listener(channel=MSG_PARTICLES, side={Side.CLIENT})
    private void c_spawnParticles(int x, int y, int z) {
        int max = RandUtils.rangei(2, 3);
        for(int i = 0; i <= max; ++i) {
            double _x = x + ranged(-.2, 1.2);
            double _y = y + ranged(-.2, 1.2);
            double _z = z + ranged(-.2, 1.2);
            Particle p = MdParticleFactory.INSTANCE.next(world(), new Vec3d(_x, _y, _z), new Vec3d(ranged(-.06, .06),
                ranged(-.06, .06), ranged(-.06, .06)));
            if (((MineRaysBase) skill).particleTexture != null) p.texture = ((MineRaysBase) skill).particleTexture;
            p.needRigidbody = false;
            Rigidbody rb = new Rigidbody();
            rb.gravity = 0.01;
            rb.entitySel = null;
            rb.blockFil = null;
            p.addMotionHandler(rb);
            world().spawnEntity(p);
        }
    }

}
