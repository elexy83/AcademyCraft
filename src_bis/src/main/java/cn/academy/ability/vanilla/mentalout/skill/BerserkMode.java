package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/**
 * Berserk Mode (Mental Out, level 4): after the incantation, the limiter of the caster's own brain breaks: Strength,
 * Haste, Speed and Jump Boost (I at 0 %, II at 50 %, III at 100 %).
 */
public class BerserkMode extends Skill {

    public static final BerserkMode INSTANCE = new BerserkMode();

    private static final List<RegistryEntry<StatusEffect>> EFFECTS = List.of(
            StatusEffects.STRENGTH, StatusEffects.HASTE, StatusEffects.SPEED, StatusEffects.JUMP_BOOST);

    private BerserkMode() {
        super("berserk_mode", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends IncantationContext<BerserkMode> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected float cpCost() {
            return lerp(500, 350);
        }

        @Override
        protected boolean perform() {
            if (!consume(lerp(100, 60), cpCost())) {
                return false;
            }
            int amplifier = MathHelper.clamp((int) (exp() * 2 + 1e-4f), 0, 2);
            int duration = (int) lerp(300, MentalOutHelper.MAX_DURATION);
            for (RegistryEntry<StatusEffect> effect : EFFECTS) {
                player.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier, false, true, true));
            }
            ctx.setCooldown((int) lerp(900, 700));
            ctx.addSkillExp(0.012f);

            MentalOutHelper.beep(player, 0.5f);
            MentalOutHelper.play(player, MOSounds.BERSERK, 1.0f, 1.0f);
            MOEffects.aura(player, MOEffects.GOLD);
            MentalOutHelper.info(player, "berserk_mode.done", new String[] { "I", "II", "III" }[amplifier],
                    MentalOutHelper.formatDuration(duration));
            return true;
        }
    }

}
