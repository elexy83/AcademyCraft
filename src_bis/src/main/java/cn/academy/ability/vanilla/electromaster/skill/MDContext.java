package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.MineDetect.*;
import static cn.lambdalib2.util.MathUtils.*;

public class MDContext extends Context<MineDetect> {

    public static final String MSG_EFFECT = "effect";
    public static final String MSG_EXECUTE = "execute";

    private final float range = lerpf(15, 30, ctx.getSkillExp());
    private final boolean isAdvanced = ctx.getSkillExp() > 0.5f && ctx.aData.getLevel() >= 4;

    public MDContext(PlayerEntity p) {
        super(p, MineDetect.INSTANCE);
    }

    private boolean consume() {
        float exp = ctx.getSkillExp();

        float cp = lerpf(1500, 1000, exp);
        float overload = lerpf(200, 180, exp);

        return ctx.consume(overload, cp);
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_onKeyDown() {
        sendToServer(MSG_EXECUTE);
    }

    @Listener(channel=MSG_EXECUTE, side={Side.SERVER})
    private void s_execute() {
        if(consume()) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, TIME));
            ctx.addSkillExp(0.008f);
            sendToClient(MSG_EFFECT, range, isAdvanced);

            float exp = ctx.getSkillExp();
            int cooldown = (int) lerpf(900, 400, exp);
            ctx.setCooldown(cooldown);
        }
        terminate();
    }

}
