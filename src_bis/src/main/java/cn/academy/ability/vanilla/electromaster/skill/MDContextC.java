package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

import static cn.academy.ability.vanilla.electromaster.skill.MDContext.*;
import static cn.academy.ability.vanilla.electromaster.skill.MineDetect.*;

/** Client only. */
@RegClientContext(MDContext.class)
public class MDContextC extends ClientContext {

    public MDContextC(MDContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT, side={Side.CLIENT})
    private void c_spawnEffects(float range, boolean advanced) {
        if(isLocal()) {
            player.getWorld().spawnEntity(
                new HandlerEntity(player, TIME, range, advanced));
            ACSounds.playClient(player, "em.minedetect", SoundCategory.AMBIENT, 0.5f);
        }
    }

}
