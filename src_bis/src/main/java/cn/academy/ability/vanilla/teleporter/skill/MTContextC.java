package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.sound.ACSounds;
import cn.academy.entity.EntityTPMarking;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.teleporter.skill.MTContext.MSG_SOUND;

/**
 * class MTContextC of MarkTeleport.scala (client only).
 */
@RegClientContext(MTContext.class)
public class MTContextC extends ClientContext {

    private final MTContext par;

    private EntityTPMarking mark;
    private int ticks = 0;

    public MTContextC(MTContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void l_start() {
        if(isLocal()) {
            mark = new EntityTPMarking(player);
            player.getWorld().spawnEntity(mark);
        }
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void l_update() {
        if(mark == null) terminate();
        ticks += 1;
        Vec3d dest = par.getDest(player, ticks);
        if(isLocal()) mark.setPosition(dest.x, dest.y, dest.z);
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void l_end() {
        if(isLocal()) mark.discard();
    }

    @Listener(channel=MSG_SOUND, side={Side.CLIENT})
    private void c_sound() {
        ACSounds.playClient(player, "tp.tp", SoundCategory.AMBIENT, .5f);
    }

}
