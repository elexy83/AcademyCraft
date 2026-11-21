package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.vecmanip.client.effect.ParabolaEffect;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

import static cn.academy.ability.vanilla.vecmanip.skill.VecAccelContext.MSG_PERFORM;

/**
 * class VecAccelContextC of VecAccel.scala (client only).
 */
@RegClientContext(VecAccelContext.class)
public class VecAccelContextC extends ClientContext {

    private final VecAccelContext par;

    public VecAccelContextC(VecAccelContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    void l_makeAlive() {
        if (isLocal()) {
            world().spawnEntity(new ParabolaEffect(par));
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    void c_perform() {
        ACSounds.playClient(player, "vecmanip.vec_accel", SoundCategory.AMBIENT, 0.35f);
    }

}
