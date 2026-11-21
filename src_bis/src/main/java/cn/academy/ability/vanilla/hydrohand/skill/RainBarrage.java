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
import net.minecraft.util.math.Vec3d;

/**
 * Rain Barrage (Hydro Hand, level 5): only under the rain, without serpent. While the key is held, the rain drops
 * around are pulled down onto the aimed target in a barrage.
 */
public class RainBarrage extends Skill {

    public static final RainBarrage INSTANCE = new RainBarrage();

    private RainBarrage() {
        super("rain_barrage", 5);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends HydroContext.Hold<RainBarrage> {

        private boolean started;
        private int ticks;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void rb_start() {
            if (!HydroHelper.rainsOn(player)) {
                HydroHelper.fail(player, "no_rain");
                terminate();
                return;
            }
            started = true;
            HydroHelper.play(player, HydroSounds.RAIN, 0.8f, 1.2f);
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void rb_tick() {
            if (!started) {
                return;
            }
            if (!HydroHelper.rainsOn(player)) {
                HydroHelper.fail(player, "no_rain");
                terminate();
                return;
            }
            int interval = Math.round(lerp(4, 2));
            if (ticks++ % interval != 0) {
                return;
            }
            if (!consume(lerp(3, 2), lerp(14, 9))) {
                terminate();
                return;
            }
            float range = lerp(18, 32);
            LivingEntity target = HydroHelper.aimedLiving(player, range);
            Vec3d to = target != null ? target.getPos().add(0, target.getHeight() * 0.6, 0) :
                    HydroHelper.aimedPoint(player, range);
            var rand = player.getRandom();
            Vec3d from = to.add((rand.nextDouble() - 0.5) * 10, 7 + rand.nextDouble() * 4, (rand.nextDouble() - 0.5) * 10);
            HydroEffects.drop(player, from, to, 3);
            if (target != null) {
                HydroHelper.attackRapid(ctx, target, lerp(1.5f, 3));
                ctx.addSkillExp(0.0006f);
            }
            if (ticks % (interval * 2) == 1) {
                HydroHelper.play(player, to, HydroSounds.SPLASH, 0.35f, 1.4f + rand.nextFloat() * 0.4f);
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void rb_end() {
            if (started) {
                ctx.setCooldown((int) lerp(30, 15));
            }
        }

    }

}
