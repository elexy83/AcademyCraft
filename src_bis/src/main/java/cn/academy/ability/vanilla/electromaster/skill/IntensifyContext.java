package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.BodyIntensify.*;
import static cn.lambdalib2.util.MathUtils.*;

public class IntensifyContext extends Context<BodyIntensify> {

    public static final String MSG_EFFECT_END = "effect_end";
    public static final String MSG_END = "end";

    private int tick = 0;
    private final float consumption = lerpf(20, 15, ctx.getSkillExp());

    private double getProbability(int ct) { return (ct - 10.0) / 18.0; }
    private int getBuffTime(int ct) { return (int) (RandUtils.ranged(1, 2) * ct *
        lerp(1.5, 2.5, ctx.getSkillExp())); }
    private int getHungerBuffTime(int ct) { return (int) (1.25f * ct); }
    private int getBuffLevel(int ct) { return (int) Math.floor(getProbability(ct)); }

    private float overload = 0f;

    public IntensifyContext(PlayerEntity p) {
        super(p, BodyIntensify.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_consume() {
        float overload = lerpf(200, 120, ctx.getSkillExp());
        ctx.consume(overload, 0);
        this.overload = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(ctx.cpData.getOverload() < overload) ctx.cpData.setOverload(overload);
        tick += 1;
        if((tick <= MAX_TIME && !ctx.consume(0, consumption)) || tick >= MAX_TOLERANT_TIME ) {
            sendToClient(MSG_EFFECT_END, false);
            terminate();
        }
    }

    @Listener(channel=MSG_END, side={Side.SERVER})
    private void s_onEnd() {
        if(tick >= MIN_TIME) {
            if(tick >= MAX_TIME) tick = MAX_TIME;
            // Random.shuffle(effects) returned a shuffled copy which was discarded: the order stays the same
            double p = getProbability(tick);
            int i = 0;
            int time = getBuffTime(tick);

            while(p > 0) {
                double a = RandUtils.ranged(0, 1);
                if(a < p) {
                    // Spawn a new buff
                    int level = getBuffLevel(tick);
                    i += 1;
                    player.addStatusEffect(createEffect(effects.get(i), level, time));
                }

                p -= 1.0;
            }

            // Also give him a hunger buff
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, getHungerBuffTime(tick), 2));
            ctx.addSkillExp(0.01f);

            int cooldown = (int) lerpf(900, 600, ctx.getSkillExp());
            ctx.setCooldown(cooldown);
            sendToClient(MSG_EFFECT_END, true);
            terminate();
        } else {
            sendToClient(MSG_EFFECT_END, false);
            terminate();
        }
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onEnd() {
        sendToServer(MSG_END);
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        sendToSelf(MSG_EFFECT_END, false);
        terminate();
    }

}
