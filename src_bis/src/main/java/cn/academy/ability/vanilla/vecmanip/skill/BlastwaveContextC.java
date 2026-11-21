package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffect;
import cn.academy.client.render.util.AnimPresets;
import cn.academy.client.render.util.IHandRenderer;
import cn.academy.client.render.util.VanillaHandRenderer;
import cn.academy.client.sound.ACSounds;
import cn.academy.datapart.HandRenderOverrideData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.vis.animation.presets.CompTransformAnim;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import java.util.function.DoubleSupplier;

import static cn.academy.ability.vanilla.vecmanip.skill.BlastwaveContext.MSG_EFFECT;
import static cn.academy.ability.vanilla.vecmanip.skill.BlastwaveContext.MSG_PERFORM;
import static cn.lambdalib2.util.RandUtils.rangef;
import static cn.lambdalib2.util.RandUtils.rangei;

/**
 * class BlastwaveContextC of DirectedBlastwave.scala (client only).
 */
@RegClientContext(BlastwaveContext.class)
public class BlastwaveContextC extends ClientContext {

    IHandRenderer handEffect;

    CompTransformAnim anim;

    DoubleSupplier timeProvider = null;

    public BlastwaveContextC(BlastwaveContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT, side={Side.CLIENT})
    private void effectAt(Vec3d pos) {
        ACSounds.playClient(world(), pos.x, pos.y, pos.z, "vecmanip.directed_blast", SoundCategory.AMBIENT, 0.5f, 1.0f);

        WaveEffect effect = new WaveEffect(world(), rangei(2, 3), 1);
        Vec3d headPosition = VecUtils.entityHeadPos(player);
        effect.setPosition(
            MathUtils.lerp(headPosition.x, pos.x, 0.7),
            MathUtils.lerp(headPosition.y, pos.y, 0.7),
            MathUtils.lerp(headPosition.z, pos.z, 0.7)
        );
        effect.setYaw(player.getHeadYaw() + rangef(-20, 20));
        effect.setPitch(player.getPitch() + rangef(-10, 10));

        world().spawnEntity(effect);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    void l_handEffectStart() {
        if (isLocal()) {
            anim = AnimPresets.createPrepareAnim();

            double init = GameTimer.getTime();
            timeProvider = () -> {
                double dt = GameTimer.getTime() - init;
                return Math.min(2.0, dt / 0.150);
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

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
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

}
