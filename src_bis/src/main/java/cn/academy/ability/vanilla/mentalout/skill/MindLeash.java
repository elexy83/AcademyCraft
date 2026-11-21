package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Mind Leash (Mental Out, level 1): the aimed passive mob follows the caster. The mobs that can be controlled
 * depend on the skill experience (chickens first, villagers at 100 %). Casting it on a follower releases it.
 */
public class MindLeash extends Skill {

    public static final MindLeash INSTANCE = new MindLeash();

    /** Experience required to control each mob type. */
    private static final Map<EntityType<?>, Float> TIERS = new HashMap<>();

    /** Required experience of the passive mobs that are not listed (e.g. from other mods). */
    private static final float OTHER_PASSIVE = 0.8f;

    static {
        tier(0.0f, EntityType.CHICKEN);
        tier(0.1f, EntityType.SHEEP, EntityType.RABBIT);
        tier(0.2f, EntityType.PIG);
        tier(0.3f, EntityType.COW, EntityType.MOOSHROOM);
        tier(0.4f, EntityType.GOAT, EntityType.TURTLE, EntityType.FROG, EntityType.ARMADILLO);
        tier(0.5f, EntityType.CAT, EntityType.OCELOT, EntityType.FOX, EntityType.PARROT, EntityType.WOLF);
        tier(0.6f, EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.LLAMA, EntityType.TRADER_LLAMA,
                EntityType.CAMEL);
        tier(0.7f, EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.BEE, EntityType.SNIFFER, EntityType.STRIDER);
        tier(0.8f, EntityType.AXOLOTL, EntityType.DOLPHIN, EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.COD,
                EntityType.SALMON, EntityType.PUFFERFISH, EntityType.TROPICAL_FISH, EntityType.TADPOLE, EntityType.BAT);
        tier(0.9f, EntityType.SNOW_GOLEM, EntityType.IRON_GOLEM, EntityType.ALLAY);
        tier(1.0f, EntityType.VILLAGER, EntityType.WANDERING_TRADER);
    }

    private static void tier(float exp, EntityType<?>... types) {
        for (EntityType<?> t : types) {
            TIERS.put(t, exp);
        }
    }

    /** @return the experience required to control the mob, or a negative value if it can't be controlled */
    public static float requiredExp(MobEntity mob) {
        Float exp = TIERS.get(mob.getType());
        if (exp != null) {
            return exp;
        }
        if (mob instanceof Monster) {
            return -1;
        }
        if (mob instanceof PassiveEntity || mob instanceof WaterCreatureEntity || mob instanceof GolemEntity ||
                mob instanceof AmbientEntity) {
            return OTHER_PASSIVE;
        }
        return -1;
    }

    private MindLeash() {
        super("mind_leash", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends TargetedContext<MindLeash> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            LivingEntity target = MentalOutHelper.aimedLiving(player, lerp(8, 16));
            if (target == null) {
                if (player.isSneaking()) {
                    int n = MindControl.releaseFollowers(player, 64);
                    MentalOutHelper.info(player, "mind_leash.released_all", n);
                } else {
                    MentalOutHelper.fail(player, "no_target");
                }
                return;
            }
            if (!(target instanceof MobEntity mob) || MentalOutHelper.isBoss(mob)) {
                MentalOutHelper.fail(player, "mind_leash.invalid");
                return;
            }
            MindState s = MindControl.state(mob);
            if (s != null && s.getMode() != MindState.MODE_NONE) {
                if (!player.getUuid().equals(s.getOwner())) {
                    MentalOutHelper.fail(player, "controlled_by_other");
                } else if (s.getMode() == MindState.MODE_FOLLOW) {
                    MindControl.release(mob);
                    MentalOutHelper.info(player, "mind_leash.released", mob.getDisplayName());
                    MentalOutHelper.beep(player, 0.8f);
                    MOEffects.puff(mob, MOEffects.GREY);
                    MentalOutHelper.play(mob, MOSounds.RELEASE, 0.8f, 1.0f);
                } else {
                    MentalOutHelper.fail(player, "mind_leash.is_guard");
                }
                return;
            }
            float required = requiredExp(mob);
            if (required < 0) {
                MentalOutHelper.fail(player, "mind_leash.invalid");
                return;
            }
            if (exp() + 1e-4f < required) {
                MentalOutHelper.fail(player, "mind_leash.too_complex", Math.round(required * 100));
                return;
            }
            if (!consume(lerp(20, 12), lerp(120, 80))) {
                return;
            }
            MindControl.control(mob, player, MindState.MODE_FOLLOW);
            ctx.setCooldown((int) lerp(40, 20));
            ctx.addSkillExp(0.006f);

            MentalOutHelper.beep(player, 1.4f);
            MOEffects.hit(mob, MOEffects.GOLD);
            MentalOutHelper.play(mob, MOSounds.KIRA, 0.8f, 1.1f);
            MentalOutHelper.info(player, "mind_leash.following", mob.getDisplayName());
        }
    }

}
