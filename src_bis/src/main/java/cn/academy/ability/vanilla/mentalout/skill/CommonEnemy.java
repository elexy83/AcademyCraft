package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Common Enemy (Mental Out, level 3): after the incantation, the entity aimed when the key is released becomes the
 * common enemy: every mob able to attack in the zone around the caster targets it, whatever its side (the suits of
 * its squad, the dogs of its pack). A boss can be designated: it isn't controlled, the others target it.
 */
public class CommonEnemy extends Skill {

    public static final CommonEnemy INSTANCE = new CommonEnemy();

    private static final double AIM_RANGE = 24;

    private CommonEnemy() {
        super("common_enemy", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends IncantationContext<CommonEnemy> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected float cpCost() {
            return lerp(400, 300);
        }

        @Override
        protected boolean perform() {
            LivingEntity enemy = MentalOutHelper.aimedLiving(player, AIM_RANGE);
            // a boss or a robot can be the common enemy (the others target it; it isn't controlled itself)
            if (enemy == null || (enemy instanceof PlayerEntity p && !MentalOutHelper.canAffectPlayer(p))) {
                MentalOutHelper.fail(player, "common_enemy.no_target");
                return false;
            }
            if (!consume(lerp(80, 50), cpCost())) {
                return false;
            }
            // an Electromaster's electromagnetic barrier (of her level or higher) stops it
            if (MentalOutHelper.blockedByBarrier(player, enemy)) {
                ctx.setCooldown((int) lerp(300, 150));
                return true;
            }
            double radius = lerp(12, 32);
            int duration = (int) lerp(300, 1200);
            int count = MindControl.commonEnemy(player, enemy, radius, duration);
            ctx.setCooldown((int) lerp(300, 150));
            ctx.addSkillExp(0.004f + Math.min(0.006f, count * 0.0005f));

            MentalOutHelper.beep(player, 0.7f);
            MentalOutHelper.play(player, MOSounds.EXTERIOR, 0.8f, 1.3f);
            MOEffects.signalSound(enemy, MOEffects.RED); // the stars light in the minds turned (MindControl)
            MentalOutHelper.info(player, "common_enemy.done", enemy.getDisplayName(), count);
            return true;
        }
    }

}
