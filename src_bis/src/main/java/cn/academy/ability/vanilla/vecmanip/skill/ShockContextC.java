package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.render.util.AnimPresets;
import cn.academy.client.render.util.IHandRenderer;
import cn.academy.client.render.util.VanillaHandRenderer;
import cn.academy.client.sound.ACSounds;
import cn.academy.datapart.HandRenderOverrideData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.vis.animation.presets.CompTransformAnim;
import net.minecraft.sound.SoundCategory;

import java.util.function.DoubleSupplier;

import static cn.academy.ability.vanilla.vecmanip.skill.ShockContext.MSG_GENERATE_EFFECT;

/**
 * class ShockContextC of DirectedShock.scala (client only).
 */
@RegClientContext(ShockContext.class)
public class ShockContextC extends ClientContext {

    IHandRenderer handEffect;

    CompTransformAnim anim;

    DoubleSupplier timeProvider = null;

    public ShockContextC(ShockContext par) {
        super(par);
    }

    @Listener(channel=MSG_GENERATE_EFFECT, side={Side.CLIENT})
    void l_effect() {
        if (isLocal()) {
            double init = GameTimer.getTime();
            timeProvider = () -> {
                double dt = GameTimer.getTime() - init;
                return dt / 0.3;
            };

            anim = AnimPresets.createPunchAnim();
            anim.perform(0);
        }
    }

    @Listener(channel=MSG_GENERATE_EFFECT, side={Side.CLIENT})
    void c_effect() {
        ACSounds.playClient(player, "vecmanip.directed_shock", SoundCategory.AMBIENT, 0.5f);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    void l_handEffectStart() {
        if (isLocal()) {
            anim = AnimPresets.createPrepareAnim();

            double init = GameTimer.getTime();
            timeProvider = () -> {
                double dt = GameTimer.getTime() - init;
                return Math.min(2.0, dt / 0.15);
            };

            handEffect = partialTicks -> {
                anim.perform(timeProvider.getAsDouble());
                VanillaHandRenderer.renderHand(partialTicks, anim.target);
            };

            HandRenderOverrideData.get(player).addInterrupt(handEffect);
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    void l_handEffectTerminate() {
        if (isLocal()) {
            HandRenderOverrideData.get(player).stopInterrupt(handEffect);
        }
    }

}
