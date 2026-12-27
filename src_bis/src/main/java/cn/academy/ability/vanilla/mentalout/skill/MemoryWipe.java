package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Memory Wipe (Mental Out, level 1): the aimed mob forgets its target and its anger. For a short while it can't
 * target the caster again, then it may aggro again normally.
 */
public class MemoryWipe extends Skill {

    public static final MemoryWipe INSTANCE = new MemoryWipe();

    private MemoryWipe() {
        super("memory_wipe", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends TargetedContext<MemoryWipe> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(10, 20));
            if (!(target instanceof MobEntity mob) || MentalOutHelper.isImmune(mob)) {
                MentalOutHelper.fail(player, "no_target");
                return;
            }
            boolean aggressive = mob.getTarget() != null || mob instanceof Monster ||
                    (mob instanceof Angerable a && a.hasAngerTime());
            if (!consume(lerp(16, 10), lerp(90, 60))) {
                return;
            }
            MindControl.wipe(mob, player, (int) lerp(100, 300));
            ctx.setCooldown((int) lerp(40, 15));
            ctx.addSkillExp(aggressive ? 0.005f : 0.001f);

            MentalOutHelper.beep(player, 1.2f);
            MOEffects.signal(mob, MOEffects.WHITE);
        }
    }

}
