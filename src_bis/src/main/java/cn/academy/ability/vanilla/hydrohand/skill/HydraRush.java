package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroMotion;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Hydra Rush (Hydro Hand, level 2): every available serpent strikes the aimed entity, one after the other, then they
 * come back.
 */
public class HydraRush extends Skill {

    public static final HydraRush INSTANCE = new HydraRush();

    /** Ticks between two serpents. */
    private static final int INTERVAL = 2;

    private HydraRush() {
        super("hydra_rush", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends HydroContext.Press<HydraRush> {

        private LivingEntity target;
        private int serpents, next, out, ticks;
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
            int n = data().available();
            if (!consume(lerp(10, 6) * n, lerp(45, 30) * n)) {
                return false;
            }
            // one blow of each kind (A, B, C, D in a random order, then random ones): each current strikes its own way
            StringBuilder kinds = new StringBuilder();
            java.util.List<Character> four = new java.util.ArrayList<>(java.util.List.of('A', 'B', 'C', 'D'));
            java.util.Collections.shuffle(four, new java.util.Random(player.getRandom().nextLong()));
            for (int i = 0; i < n; ++i) {
                kinds.append(i < 4 ? four.get(i) : HydroMotion.KINDS.charAt(player.getRandom().nextInt(4)));
            }
            out = HydroMotion.rushFirstTicks(Math.hypot(aimed.getX() - player.getX(), aimed.getZ() - player.getZ()));
            data().reserveAway(n, out + INTERVAL * (n - 1) + 24);
            target = aimed;
            serpents = n;
            damage = lerp(4, 8);
            HydroEffects.rush(player, aimed, kinds.toString(), out, INTERVAL);
            HydroHelper.play(player, HydroSounds.SWISH, 0.9f, 1.1f);
            ctx.setCooldown((int) lerp(60, 30));
            return true;
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void hr_tick() {
            if (target == null) {
                return;
            }
            ++ticks;
            while (next < serpents && ticks >= out + next * INTERVAL) {
                ++next;
                if (target.isAlive() && target.getWorld() == player.getWorld() &&
                        target.squaredDistanceTo(player) < 24 * 24) {
                    HydroHelper.attackRapid(ctx, target, damage);
                    HydroHelper.knockback(target, player.getX(), player.getZ(), 0.15, 0.08);
                    HydroHelper.play(target, HydroSounds.SPLASH, 0.5f, 1.1f + 0.08f * next);
                    ctx.addSkillExp(0.003f);
                }
            }
            if (next >= serpents) {
                target = null;
                terminate();
            }
        }

    }

}
