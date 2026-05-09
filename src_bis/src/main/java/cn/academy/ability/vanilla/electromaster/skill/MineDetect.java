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
 * Mine Detect — Electromaster level 4. One-shot scan: temporarily blinds the player
 * while revealing all ore blocks in range as glowing markers.
 *
 * Server logic: consume CP+overload, apply blindness, set exp/cooldown.
 * Client logic (ore highlighting): TODO — requires custom render entity (HandlerEntity).
 *
 * Port of MineDetect.scala (Forge 1.12.2).
 */
public class MineDetect extends Skill {

    public static final MineDetect INSTANCE = new MineDetect();

    private static final int EFFECT_DURATION = 100; // ticks

    public MineDetect() { super("mine_detect", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MDContext(p, this));
    }

    public static class MDContext extends Context<MineDetect> {

        private static final String MSG_EXECUTE = "execute";
        private static final String MSG_EFFECT  = "effect";

        public MDContext(PlayerEntity p, MineDetect s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote())  sendToServer(MSG_EXECUTE); });
            listen(MSG_EXECUTE, args -> { if (!isRemote()) s_execute();               });
        }

        private void s_execute() {
            float exp     = AbilityData.get(player).getSkillExp(skill);
            float cp      = lerp(1500, 1000, exp);
            float overload = lerp(200, 180, exp);

            if (CPData.get(player).perform(overload, cp)) {
                // Apply brief blindness to sell the "sonar" effect
                player.addStatusEffect(
                    new StatusEffectInstance(StatusEffects.BLINDNESS, EFFECT_DURATION));

                float range = lerp(15, 30, exp);
                AbilityData.get(player).addSkillExp(player, skill, 0.008f);
                CooldownData.of(player).set(skill, (int) lerp(900, 400, exp));
                sendToClient(MSG_EFFECT, String.valueOf(range));
                // TODO: send ore block positions to client for custom render entity
            }
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
