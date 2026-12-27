package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.cyborg.CyborgEffects;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Base context of the Mental Out skills: they need the remote control in a hand. Not part of the original mod.
 */
public abstract class MentalOutContext<S extends Skill> extends Context<S> {

    static final String MSG_PERFORM = "mo_perform";

    protected MentalOutContext(PlayerEntity player, S skill) {
        super(player, skill);
    }

    /** Client, when the key goes down: without the remote, tells the player and stops. */
    protected boolean checkRemoteLocal() {
        if (!MentalOutHelper.holdsRemote(player)) {
            MentalOutHelper.fail(player, "need_remote");
            terminate();
            return false;
        }
        return true;
    }

    @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
    private void mo_serverAlive() {
        if (!MentalOutHelper.holdsRemote(player)) {
            terminate();
        }
    }

    protected float exp() {
        return ctx.getSkillExp();
    }

    /** Linear interpolation by the skill experience. */
    protected float lerp(float atZero, float atFull) {
        return MathUtils.lerpf(atZero, atFull, ctx.getSkillExp());
    }

    /** Consumes the CP and overload (scaled by the skill config); false if the player can't afford them. */
    protected boolean consume(float overload, float cp) {
        if (!ctx.consume(overload, cp)) {
            return false;
        }
        if (!isRemote() && !MentalOutHelper.remoteInHand(player)) {
            CyborgEffects.strain(player); // cast with a Quick Iris
        }
        return true;
    }

}
