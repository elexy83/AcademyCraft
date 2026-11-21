package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.vecmanip.client.effect.PlasmaBodyEffect;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

/**
 * class PlasmaCannonContextC of PlasmaCannon.scala (client only).
 */
@RegClientContext(PlasmaCannonContext.class)
public class PlasmaCannonContextC extends ClientContext {

    private final PlasmaCannonContext self;

    private FollowEntitySound sound;

    private PlasmaBodyEffect effect;

    public PlasmaCannonContextC(PlasmaCannonContext self) {
        super(self);
        this.self = self;
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void c_begin() {
        effect = new PlasmaBodyEffect(world(), self);
        effect.setPosition(self.chargePosition.x, self.chargePosition.y, self.chargePosition.z);

        world().spawnEntity(new Tornado(self));
        world().spawnEntity(effect);

        sound = new FollowEntitySound(player, "vecmanip.plasma_cannon", SoundCategory.AMBIENT);
        ACSounds.playClient(sound);
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_terminate() {
        sound.stop();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_tick() {
        if (self.state == PlasmaCannonContext.STATE_GO) {
            self.tryMove();
        }
        effect.setPosition(self.chargePosition.x, self.chargePosition.y, self.chargePosition.z);
    }

}
