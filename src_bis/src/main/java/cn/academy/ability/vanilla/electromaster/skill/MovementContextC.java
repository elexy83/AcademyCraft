package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.render.util.ACRenderingHelper;
import cn.academy.client.render.util.ArcPatterns;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.entity.EntityArc;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.MagMovement.*;
import static cn.academy.ability.vanilla.electromaster.skill.MovementContext.*;

/** Client only. */
@RegClientContext(MovementContext.class)
public class MovementContextC extends ClientContext {

    private EntityArc arc = null;
    private FollowEntitySound sound = null;

    public MovementContextC(MovementContext par) {
        super(par);
    }

    @Listener(channel=MSG_EFFECT_START, side={Side.CLIENT})
    private void c_startEffect() {
        arc = new EntityArc(player, ArcPatterns.thinContiniousArc);
        arc.lengthFixed = false;
        arc.texWiggle = 1;
        arc.showWiggle = 0.1;
        arc.hideWiggle = 0.6;

        player.getWorld().spawnEntity(arc);

        sound = new FollowEntitySound(player, SOUND, SoundCategory.AMBIENT).setLoop();
        ACSounds.playClient(sound);
    }

    @Listener(channel=MSG_EFFECT_UPDATE, side={Side.CLIENT})
    private void c_updateEffect(Vec3d target) {
        arc.setFromTo(player.getX(), player.getY() + ACRenderingHelper.getHeightFix(player), player.getZ(), target.x,
            target.y, target.z);
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_endEffect() {
        if(arc != null) arc.discard();
        if(sound != null) sound.stop();
    }

}
