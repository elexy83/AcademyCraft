package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import cn.academy.mixin.FoxEntityInvoker;
import cn.academy.mixin.OcelotEntityInvoker;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.FoxEntity;
import net.minecraft.entity.passive.OcelotEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;

/**
 * Affection Implant (Mental Out, level 2): implants friendly thoughts. On a tameable animal: a chance (the skill
 * experience, at least 10 %) to tame it. On a villager: a guaranteed discount of the skill experience (at least 5 %)
 * for some minutes, not cumulative (casting it again replaces it).
 */
public class AffectionImplant extends Skill {

    public static final AffectionImplant INSTANCE = new AffectionImplant();

    private AffectionImplant() {
        super("affection_implant", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** Whether the animal can be tamed (or made trusting) by the player. */
    static boolean canTame(LivingEntity e, PlayerEntity player) {
        if (e instanceof TameableEntity t) {
            return !t.isTamed();
        }
        if (e instanceof AbstractHorseEntity h) {
            return !h.isTame();
        }
        if (e instanceof FoxEntity fox) {
            return !((FoxEntityInvoker) fox).ac$getTrustedUuids().contains(player.getUuid());
        }
        if (e instanceof OcelotEntity ocelot) {
            return !((OcelotEntityInvoker) ocelot).ac$isTrusting();
        }
        return false;
    }

    static boolean isTameable(LivingEntity e) {
        return e instanceof TameableEntity || e instanceof AbstractHorseEntity || e instanceof FoxEntity ||
                e instanceof OcelotEntity;
    }

    static void tame(LivingEntity e, PlayerEntity player) {
        if (e instanceof TameableEntity t) {
            // What feeding does in vanilla (WolfEntity / CatEntity#tryTame)
            t.setOwner(player);
            t.getNavigation().stop();
            MindControl.setTarget(t, null);
            t.setSitting(true);
        } else if (e instanceof AbstractHorseEntity h) {
            // AbstractHorseEntity#bondWithPlayer, without the vanilla heart particles (the skill has its own effect)
            h.setOwnerUuid(player.getUuid());
            h.setTame(true);
            if (player instanceof ServerPlayerEntity sp) {
                Criteria.TAME_ANIMAL.trigger(sp, h);
            }
        } else if (e instanceof FoxEntity fox) {
            ((FoxEntityInvoker) fox).ac$addTrustedUuid(player.getUuid());
        } else if (e instanceof OcelotEntity ocelot) {
            ((OcelotEntityInvoker) ocelot).ac$setTrusting(true);
        }
    }

    public static class Ctx extends TargetedContext<AffectionImplant> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(8, 14));
            if (target == null) {
                MentalOutHelper.fail(player, "no_target");
                return;
            }

            if (target instanceof VillagerEntity villager) {
                if (villager.isBaby()) {
                    MentalOutHelper.fail(player, "affection_implant.invalid");
                    return;
                }
                if (!consume(lerp(40, 25), lerp(200, 140))) {
                    return;
                }
                float discount = Math.max(0.05f, exp());
                int duration = (int) lerp(2400, MentalOutHelper.MAX_DURATION);
                MindControl.setDiscount(villager, player, discount, duration);
                ctx.setCooldown((int) lerp(100, 40));
                ctx.addSkillExp(0.005f);

                MentalOutHelper.beep(player, 1.5f);
                MentalOutHelper.play(villager, SoundEvents.ENTITY_VILLAGER_YES, 1.0f, 1.0f);
                MentalOutHelper.play(villager, MOSounds.KIRA, 0.8f, 1.25f);
                MOEffects.signal(villager, MOEffects.PINK);
                MentalOutHelper.info(player, "affection_implant.discount", Math.round(discount * 100),
                        MentalOutHelper.formatDuration(duration));
                return;
            }

            if (!isTameable(target)) {
                MentalOutHelper.fail(player, "affection_implant.invalid");
                return;
            }
            if (!canTame(target, player)) {
                MentalOutHelper.fail(player, "affection_implant.already");
                return;
            }
            if (!consume(lerp(40, 25), lerp(200, 140))) {
                return;
            }
            float chance = Math.max(0.1f, exp());
            boolean success = player.getRandom().nextFloat() < chance;
            if (success) {
                // A follower that becomes a pet is no longer leashed by the mind
                MindState s = MindControl.state(target);
                if (target instanceof MobEntity mob && s != null && s.getMode() == MindState.MODE_FOLLOW &&
                        player.getUuid().equals(s.getOwner())) {
                    MindControl.release(mob);
                }
                tame(target, player);
                MOEffects.signal(target, MOEffects.PINK);
                MentalOutHelper.play(target, MOSounds.KIRA, 0.8f, 1.25f);
                MentalOutHelper.info(player, "affection_implant.tamed", target.getDisplayName());
                ctx.addSkillExp(0.008f);
            } else {
                MOEffects.resist(target, MOEffects.PINK); // the star lit, then broken
                MentalOutHelper.play(target, MOSounds.RESIST, 0.8f, 1.0f);
                MentalOutHelper.fail(player, "affection_implant.resisted", Math.round(chance * 100));
                ctx.addSkillExp(0.003f);
            }
            ctx.setCooldown((int) lerp(100, 40));
            MentalOutHelper.beep(player, success ? 1.6f : 0.9f);
        }
    }

}
