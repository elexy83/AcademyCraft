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
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.vecmanip.skill.VecReflectionContext.MSG_EFFECT;
import static cn.academy.ability.vanilla.vecmanip.skill.VecReflectionContext.MSG_REFLECT_ENTITY;
import static cn.lambdalib2.util.VecUtils.entityHeadPos;

/**
 * class VecReflectionContextC of VecReflection.scala (client only).
 */
@RegClientContext(VecReflectionContext.class)
public class VecReflectionContextC extends ClientContext {

    private final VecReflectionContext par;

    private IActivateHandler activateHandler;
    private final WaveEffectUI ui = new WaveEffectUI(0.4f, 110, 1.6f);

    public VecReflectionContextC(VecReflectionContext par) {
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

    @Listener(channel=MSG_REFLECT_ENTITY, side={Side.CLIENT})
    private void c_reflectEntity(Entity ent) {
        VecReflectionContext.reflect(ent, player);
        if (ent instanceof IVecReflectable r) { // port addition
            r.onVecReflected(player);
        }
        reflectEffect(entityHeadPos(ent));
    }

    @Listener(channel=MSG_EFFECT, side={Side.CLIENT})
    private void reflectEffect(Vec3d point) {
        WaveEffect eff = new WaveEffect(world(), 2, 1.1);
        eff.setPosition(point.x, point.y, point.z);
        eff.setYaw(player.getHeadYaw());
        eff.setPitch(player.getPitch());

        world().spawnEntity(eff);

        playSound(point);
    }

    private void playSound(Vec3d pos) {
        ACSounds.playClient(world(), pos.x, pos.y, pos.z, "vecmanip.vec_reflection", SoundCategory.AMBIENT, 0.5f, 1.0f);
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent evt) {
        if (evt.getType() == ElementType.CROSSHAIRS) {
            ScaledResolution r = evt.getResolution();
            ui.onFrame(r.getScaledWidth(), r.getScaledHeight());
        }
    }

}
