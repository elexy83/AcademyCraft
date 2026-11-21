package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.entity.EntityDiamondShield;
import cn.academy.entity.EntityRippleMark;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.meltdowner.skill.JEContext.*;

/**
 * class JEContextC of JetEngine.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(JEContext.class)
public class JEContextC extends ClientContext {

    private final float TIME = 8;

    private EntityRippleMark mark;

    private Vec3d target;
    private final Vec3d start;

    private boolean isMarking = false;
    private int ticks = 0;

    public JEContextC(JEContext par) {
        super(par);
        start = new Vec3d(player.getX(), player.getY(), player.getZ());
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void l_spawnMark() {
        if(isLocal()) {
            isMarking = true;
            mark = new EntityRippleMark(world());
            world().spawnEntity(mark);
            mark.color.set(51, 255, 51, 179);
            // Port addition at the user's request (2026-11-13): the rings face the camera, as a target
            mark.faceViewer = true;
        }
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void l_updateMark() {
        if(isLocal() && isMarking) {
            Vec3d dest = getDest();
            mark.setPosition(dest.x, dest.y, dest.z);
        }
    }

    @Listener(channel=MSG_MARK_END, side={Side.CLIENT})
    private void l_endMark() {
        if(isLocal()) {
            isMarking = false;
            mark.discard();
        }
    }

    private Vec3d getDest() {
        return Raytrace.getLookingPos(player, 12, EntitySelectors.nothing()).getLeft();
    }

    //TRIGGER
    private EntityDiamondShield entity;
    private boolean isTriggering = false;

    @Listener(channel=MSG_TRIGGER, side={Side.CLIENT})
    private void c_tStartEffect(Vec3d _target) {
        target = _target;
        isTriggering = true;
        entity = new EntityDiamondShield(player);
        world().spawnEntity(entity);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_tUpdateEffect() {
        if(isTriggering) {
            ticks += 1;
            if (isLocal()) player.getAbilities().setWalkSpeed(0.07f);
            for (int i = 0; i <= 10; ++i) {
                Vec3d pos2 = VecUtils.lerp(start, target, 3 * ticks / TIME);
                Particle p = MdParticleFactory.INSTANCE.next(world(), VecUtils.add(new Vec3d(player.getX(), player.getY(), player.getZ()),
                    new Vec3d(RandUtils.ranged(-.3, .3), RandUtils.ranged(-.3, .3), RandUtils.ranged(-.3, .3))),
                    new Vec3d(RandUtils.ranged(-.02, .02), RandUtils.ranged(-.02, .02), RandUtils.ranged(-.02, .02)));
                world().spawnEntity(p);
            }
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_tEndEffect() {
        if(mark != null) mark.discard();

        if(isTriggering) {
            if (isLocal()) player.getAbilities().setWalkSpeed(0.1f);
            entity.discard();
        }
        isTriggering = false;
    }

}
