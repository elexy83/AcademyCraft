package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Mind Scramble (Mental Out, level 2): the aimed aggressive mob attacks another aggressive mob nearby; without one, a
 * NPC (villager, wandering trader); at last another player (if the config allows it).
 */
public class MindScramble extends Skill {

    public static final MindScramble INSTANCE = new MindScramble();

    private MindScramble() {
        super("mind_scramble", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends TargetedContext<MindScramble> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(10, 18));
            if (!(target instanceof MobEntity mob) || MentalOutHelper.isImmune(mob) || !MentalOutHelper.isAggressive(mob)) {
                MentalOutHelper.fail(player, "mind_scramble.invalid");
                return;
            }
            if (MentalOutHelper.isAllyOf(mob, player)) {
                MentalOutHelper.fail(player, "mind_scramble.ally");
                return;
            }
            double radius = lerp(8, 16);
            LivingEntity victim = MindControl.pickScrambleVictim(mob, player.getUuid(), radius);
            if (victim == null) {
                MentalOutHelper.fail(player, "mind_scramble.no_victim");
                return;
            }
            if (!consume(lerp(35, 22), lerp(180, 130))) {
                return;
            }
            MindControl.force(mob, victim, (int) lerp(200, 1200), MindState.FORCED_SCRAMBLE, player, radius);
            ctx.setCooldown((int) lerp(100, 50));
            ctx.addSkillExp(0.006f);

            MentalOutHelper.beep(player, 1.0f);
            MOEffects.signal(mob, MOEffects.RED);
            MentalOutHelper.info(player, "mind_scramble.done", mob.getDisplayName(), victim.getDisplayName());
        }
    }

}
