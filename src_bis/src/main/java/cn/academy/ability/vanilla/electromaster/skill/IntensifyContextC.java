package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.auxgui.CurrentChargingHUD;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.entity.EntityIntensifyEffect;
import cn.lambdalib2.auxgui.AuxGuiHandler;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.BodyIntensify.*;
import static cn.academy.ability.vanilla.electromaster.skill.IntensifyContext.*;

/** Client only. */
@RegClientContext(IntensifyContext.class)
public class IntensifyContextC extends ClientContext {

    FollowEntitySound loopSound = null;

    CurrentChargingHUD hud = null;

    public IntensifyContextC(IntensifyContext par) {
        super(par);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void c_startEffect() {
        if(isLocal()) {
            loopSound = new FollowEntitySound(player, LOOP_SOUND, SoundCategory.AMBIENT).setLoop();
            hud = new CurrentChargingHUD();
            ACSounds.playClient(loopSound);
            AuxGuiHandler.register(hud);
        }
    }

    @Listener(channel=MSG_EFFECT_END, side={Side.CLIENT})
    private void c_endEffect(boolean performed) {
        if(isLocal()) {
            if(loopSound != null) loopSound.stop();
            if(hud != null) hud.startBlend(performed);
        }

        if(performed) {
            ACSounds.playClient(player, ACTIVATE_SOUND,SoundCategory.AMBIENT, 0.5f);
            player.getWorld().spawnEntity(new EntityIntensifyEffect(player));
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_terminated() {
        if(loopSound != null) loopSound.stop();
        if(hud != null) hud.startBlend(false);
    }
}
