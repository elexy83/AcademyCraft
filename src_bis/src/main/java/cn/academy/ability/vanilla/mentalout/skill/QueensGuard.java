package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MentalOutData;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Queen's Guard (Mental Out, level 4): the aimed mob becomes a bodyguard, like a tamed wolf: it follows the caster,
 * attacks what she attacks and what attacks her. 1 guard at 0 %, +1 every 20 % (6 at 100 %).
 * Casting it on a guard releases it; on a follower of Mind Leash, turns it into a guard.
 */
public class QueensGuard extends Skill {

    public static final QueensGuard INSTANCE = new QueensGuard();

    private QueensGuard() {
        super("queens_guard", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static int maxGuards(float exp) {
        return 1 + (int) (exp * 5 + 1e-4f);
    }

    public static class Ctx extends TargetedContext<QueensGuard> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            ServerPlayerEntity owner = (ServerPlayerEntity) player;
            MindControl.validateGuards(owner);

            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(10, 18));
            if (target == null) {
                if (player.isSneaking()) {
                    int n = MindControl.releaseAllGuards(owner);
                    MentalOutHelper.info(player, "queens_guard.released_all", n);
                } else {
                    MentalOutHelper.fail(player, "no_target");
                }
                return;
            }
            if (!(target instanceof MobEntity mob) || MentalOutHelper.isBoss(mob)) {
                MentalOutHelper.fail(player, "queens_guard.invalid");
                return;
            }
            MindState s = MindControl.state(mob);
            if (s != null && s.getMode() != MindState.MODE_NONE && !player.getUuid().equals(s.getOwner())) {
                MentalOutHelper.fail(player, "controlled_by_other");
                return;
            }
            if (s != null && s.getMode() == MindState.MODE_GUARD) {
                MindControl.releaseGuard(owner, mob);
                MentalOutHelper.info(player, "queens_guard.released", mob.getDisplayName());
                MentalOutHelper.beep(player, 0.8f);
                MOEffects.puff(mob, MOEffects.GREY);
                MentalOutHelper.play(mob, MOSounds.RELEASE, 0.8f, 0.9f);
                return;
            }
            if (!MentalOutHelper.canAttack(mob)) {
                MentalOutHelper.fail(player, "queens_guard.invalid");
                return;
            }
            int max = maxGuards(exp());
            int count = MentalOutData.get(player).guards().size();
            if (count >= max) {
                MentalOutHelper.fail(player, "queens_guard.full", max);
                return;
            }
            if (!consume(lerp(60, 40), lerp(300, 220))) {
                return;
            }
            MindControl.addGuard(owner, mob);
            ctx.setCooldown((int) lerp(200, 100));
            ctx.addSkillExp(0.01f);

            MentalOutHelper.beep(player, 1.6f);
            MentalOutHelper.play(mob, MOSounds.KIRA, 0.9f, 0.9f);
            MOEffects.hit(mob, MOEffects.GOLD);
            MentalOutHelper.info(player, "queens_guard.done", mob.getDisplayName(), count + 1, max);
        }
    }

}
