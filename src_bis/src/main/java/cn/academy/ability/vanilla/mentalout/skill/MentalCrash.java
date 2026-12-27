package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Mental Crash (Mental Out, level 3): the aimed entity's mind crashes, it is frozen and can do nothing.
 */
public class MentalCrash extends Skill {

    public static final MentalCrash INSTANCE = new MentalCrash();

    private MentalCrash() {
        super("mental_crash", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends TargetedContext<MentalCrash> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(10, 20));
            if (target == null || MentalOutHelper.isImmune(target) ||
                    !(target instanceof MobEntity || target instanceof PlayerEntity)) {
                MentalOutHelper.fail(player, "no_target");
                return;
            }
            if (target instanceof PlayerEntity p && !MentalOutHelper.canAffectPlayer(p)) {
                MentalOutHelper.fail(player, "player_protected");
                return;
            }
            if (!consume(lerp(50, 35), lerp(260, 180))) {
                return;
            }
            // an Electromaster's electromagnetic barrier (of her level or higher) stops it
            if (MentalOutHelper.blockedByBarrier(player, target)) {
                ctx.setCooldown((int) lerp(200, 80));
                return;
            }
            int duration = (int) lerp(40, MentalOutHelper.MAX_DURATION);
            if (target instanceof MobEntity mob) {
                MindControl.freeze(mob, duration);
            } else {
                MindControl.freezePlayer((PlayerEntity) target, player, duration);
            }
            ctx.setCooldown((int) lerp(200, 80));
            ctx.addSkillExp(0.006f);

            MentalOutHelper.beep(player, 0.6f);
            MentalOutHelper.play(target, MOSounds.CRASH, 0.9f, 1.0f);
            MOEffects.signal(target, MOEffects.WHITE); // then back every 4 s while frozen (MindControl)
        }
    }

}
