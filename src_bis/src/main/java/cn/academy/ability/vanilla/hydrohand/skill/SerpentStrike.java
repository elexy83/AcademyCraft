package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Serpent Strike (Hydro Hand, level 1): a serpent darts at the aimed entity, hits it and comes back.
 */
public class SerpentStrike extends Skill {

    public static final SerpentStrike INSTANCE = new SerpentStrike();

    private SerpentStrike() {
        super("serpent_strike", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends HydroContext.Press<SerpentStrike> {

        private LivingEntity target;
        private int hitTick, ticks;
        private float damage;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            if (!HydroHelper.checkSerpents(player, 1)) {
                return false;
            }
            LivingEntity aimed = HydroHelper.aimedLiving(player, lerp(10, 16));
            if (aimed == null) {
                HydroHelper.fail(player, "no_target");
                return false;
            }
            if (!consume(lerp(14, 9), lerp(60, 40))) {
                return false;
            }
            int out = flightTicks(player, aimed);
            data().reserveFor(1, out * 2 + 2);
            target = aimed;
            hitTick = out;
            damage = lerp(5, 10);
            HydroEffects.strike(player, aimed, out, 0);
            HydroHelper.play(player, HydroSounds.SWISH, 0.7f, 1.4f);
            ctx.setCooldown((int) lerp(16, 6));
            return true;
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void ss_tick() {
            if (target == null || ++ticks < hitTick) {
                return;
            }
            if (target.isAlive() && target.getWorld() == player.getWorld() && target.squaredDistanceTo(player) < 24 * 24) {
                ctx.attack(target, damage);
                HydroHelper.knockback(target, player.getX(), player.getZ(), 0.35, 0.15);
                HydroEffects.splash(target, target.getPos().add(0, target.getHeight() * 0.6, 0), 0.9f);
                HydroHelper.play(target, HydroSounds.SPLASH_BIG, 0.6f, 1.2f);
                ctx.addSkillExp(0.006f);
            }
            target = null;
            terminate();
        }

    }

}
