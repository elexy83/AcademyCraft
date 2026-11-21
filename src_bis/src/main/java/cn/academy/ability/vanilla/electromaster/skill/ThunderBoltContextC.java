package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.render.util.ArcPatterns;
import cn.academy.client.sound.ACSounds;
import cn.academy.entity.EntityArc;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.entityx.handlers.Life;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;

import static cn.academy.ability.vanilla.electromaster.skill.ThunderBolt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ThunderBoltContext.*;

/** Client only. */
@RegClientContext(ThunderBoltContext.class)
public class ThunderBoltContextC extends ClientContext {

    public ThunderBoltContextC(ThunderBoltContext par) {
        super(par);
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    private void c_spawnEffect(AttackData _ad) {
        AttackData ad = _ad;

        for(int i = 0; i <= 2; ++i) {
            EntityArc mainArc = new EntityArc(player, ArcPatterns.strongArc);
            mainArc.length = RANGE;
            player.getWorld().spawnEntity(mainArc);
            mainArc.addMotionHandler(new Life(20));
        }

        for (Entity e : ad.aoes) {
            EntityArc aoeArc = new EntityArc(player, ArcPatterns.aoeArc);
            aoeArc.lengthFixed = false;
            aoeArc.setFromTo(ad.point.x, ad.point.y, ad.point.z,
                e.getX(), e.getY() + e.getStandingEyeHeight(), e.getZ());
            aoeArc.addMotionHandler(new Life(RandUtils.rangei(15, 25)));
            player.getWorld().spawnEntity(aoeArc);
        }

        ACSounds.playClient(player, "em.arc_strong", SoundCategory.AMBIENT, 0.6f);
    }

}
