package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.ClientRuntime.ActivateHandlers;
import cn.academy.ability.context.ClientRuntime.IActivateHandler;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffect;
import cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffectUI;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.RenderGameOverlayEvent;
import cn.lambdalib2.event.forge.RenderGameOverlayEvent.ElementType;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.ScaledResolution;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.vecmanip.skill.VecDeviationContext.MSG_PLAY;
import static cn.academy.ability.vanilla.vecmanip.skill.VecDeviationContext.MSG_STOP_ENTITY;

/**
 * class VecDeviationContextC of VecDeviation.scala (client only).
 * <p>
 * Kept from the original: the "deviated" mark is server side data, so c_stopEntity never shows the wave effect (nor
 * plays the sound) on the client. onRenderOverlay receives both the Pre and the Post crosshair events (the ripples are
 * drawn twice per frame, as in 1.12).
 */
@RegClientContext(VecDeviationContext.class)
public class VecDeviationContextC extends ClientContext {

    private final VecDeviationContext par;

    private IActivateHandler activateHandler;
    private final WaveEffectUI ui = new WaveEffectUI(0.2f, 100, 1.4f);

    public VecDeviationContextC(VecDeviationContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void l_alive() {
        if (isLocal()) {
            activateHandler = ActivateHandlers.terminatesContext(par);
            ClientRuntime.instance().addActivateHandler(activateHandler);
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void l_terminate() {
        if (isLocal()) {
            ClientRuntime.instance().removeActiveHandler(activateHandler);
            MinecraftForge.EVENT_BUS.unregister(this);
        }
    }

    @Listener(channel=MSG_STOP_ENTITY, side={Side.CLIENT})
    void c_stopEntity(Entity ent) {
        if (EntityAffection.isMarked(ent)) {
            WaveEffect eff = new WaveEffect(world(), 1, 0.6);
            Vec3d pos = VecUtils.entityHeadPos(ent);
            eff.setPosition(pos.x, pos.y, pos.z);
            eff.setYaw(player.getYaw());
            eff.setPitch(player.getPitch());

            world().spawnEntity(eff);
            playSound(eff.getPos());
        }

        ent.setVelocity(0, 0, 0);
    }

    @Listener(channel=MSG_PLAY, side={Side.CLIENT})
    private void playSound(Vec3d pos) {
        ACSounds.playClient(world(), pos.x, pos.y, pos.z, "vecmanip.vec_deviation", SoundCategory.AMBIENT, 0.5f, 1.0f);
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent evt) {
        if (evt.getType() == ElementType.CROSSHAIRS) {
            ScaledResolution r = evt.getResolution();
            ui.onFrame(r.getScaledWidth(), r.getScaledHeight());
        }
    }

}
