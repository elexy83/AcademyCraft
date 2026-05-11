package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Body Intensify — Electromaster level 3.
 * Hold key to charge; release at 10–100 ticks to gain a random set of buffs
 * (speed, jump, regen, strength, resistance). Longer charge = more/stronger buffs.
 *
 * Port of BodyIntensify.scala (Forge 1.12.2).
 */
public class BodyIntensify extends Skill {

    public static final BodyIntensify INSTANCE = new BodyIntensify();

    public BodyIntensify() { super("body_intensify", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new IntensifyContext(p, this));
    }

    public static class IntensifyContext extends Context<BodyIntensify> {

        private static final String MSG_END        = "end";
        private static final String MSG_EFFECT_END = "effect_end";

        private static final int MIN_TIME         = 10;
        private static final int MAX_TIME         = 40;
        private static final int MAX_TOLERANT_TIME = 100;

        private int   tick         = 0;
        private float exp          = 0f;
        private float consumption  = 0f;
        private float overloadKeep = 0f;

        public IntensifyContext(PlayerEntity p, BodyIntensify s) { super(p, s); }

        @Environment(EnvType.CLIENT)
        private cn.academy.entity.EntitySurroundArc effect;

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> {
                if (!isRemote()) {
                    s_consume();
                } else {
                    effect = new cn.academy.entity.EntitySurroundArc(cn.academy.entity.ACEntities.SURROUND_ARC, player);
                    effect.setArcType(cn.academy.entity.EntitySurroundArc.ArcType.NORMAL);
                    effect.life = 10000;
                    player.getWorld().spawnEntity(effect);
                }
            });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_onTick();              });
            listen(MSG_KEYUP,      args -> { if (isRemote())  sendToServer(MSG_END);   });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();             });
            listen(MSG_END,        args -> { if (!isRemote()) s_onEnd();               });
            listen(MSG_EFFECT_END, args -> {
                if (isRemote() && effect != null) {
                    effect.discard();
                    effect = null;
                }
            });
        }

        private void s_consume() {
            exp = AbilityData.get(player).getSkillExp(skill);
            consumption = lerp(20, 15, exp);
            float overload = lerp(200, 120, exp);
            CPData.get(player).perform(overload, 0);
            overloadKeep = CPData.get(player).getOverload();
        }

        private void s_onTick() {
            CPData cpData = CPData.get(player);
            if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);
            tick++;
            if ((tick <= MAX_TIME && !cpData.perform(0, consumption)) || tick >= MAX_TOLERANT_TIME) {
                sendToClient(MSG_EFFECT_END);
                terminate();
            }
        }

        private void s_onEnd() {
            exp = AbilityData.get(player).getSkillExp(skill);
            int ct = Math.min(tick, MAX_TIME);
            if (ct >= MIN_TIME) {
                applyBuffs(ct);
                AbilityData.get(player).addSkillExp(player, skill, 0.01f);
                CooldownData.of(player).set(skill, (int) lerp(900, 600, exp));
                sendToClient(MSG_EFFECT_END);
            } else {
                sendToClient(MSG_EFFECT_END);
            }
            terminate();
        }

        private void applyBuffs(int ct) {
            int buffTime = (int)((1 + player.getRandom().nextFloat()) * ct * lerp(1.5f, 2.5f, exp));
            int level    = (int) Math.floor(getProbability(ct));
            float prob   = (float) getProbability(ct);

            // Apply random subset of buffs based on probability
            StatusEffectInstance[] effects = {
                new StatusEffectInstance(StatusEffects.SPEED,        buffTime, Math.min(level, 3)),
                new StatusEffectInstance(StatusEffects.JUMP_BOOST,   buffTime, Math.min(level, 1)),
                new StatusEffectInstance(StatusEffects.REGENERATION, buffTime, Math.min(level, 1)),
                new StatusEffectInstance(StatusEffects.STRENGTH,     buffTime, Math.min(level, 1)),
                new StatusEffectInstance(StatusEffects.RESISTANCE,   buffTime, Math.min(level, 1))
            };

            // Shuffle and apply effects based on prob
            float remaining = prob;
            for (StatusEffectInstance eff : effects) {
                if (remaining <= 0) break;
                if (player.getRandom().nextFloat() < remaining) {
                    player.addStatusEffect(eff);
                }
                remaining -= 1.0f;
            }

            // Apply hunger penalty
            int hungerTime = (int)(1.25f * ct);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, hungerTime, 2));
        }

        private double getProbability(int ct) { return (ct - 10.0) / 18.0; }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
