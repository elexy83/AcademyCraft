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
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Rain Barrage (Hydro Hand, level 5): only under the rain, without serpent. While the key is held, the falling rain
 * drops round the aimed target stop, turn to it and fly into it as needles (10B), in a barrage.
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
        /** The needles flying (10B): when each hits, and whom. */
        private final List<Pending> pending = new ArrayList<>();

        private record Pending(int due, LivingEntity target) {}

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
            hitDue(false);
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
            Random rand = player.getRandom();
            Vec3d[] n = needle(target, target != null ? null : HydroHelper.aimedPoint(player, range), rand);
            HydroEffects.needle(player, n[0], n[1], n[2]);
            if (target != null) {
                // it hits when the needle does: it turns (0.12 s), then flies at 16 blocks a second
                pending.add(new Pending(ticks + (int) Math.round(20 * (0.12 + n[0].distanceTo(n[1]) / 16)), target));
            }
            if (ticks % (interval * 2) == 1) {
                HydroHelper.play(player, n[1], HydroSounds.SPLASH, 0.35f, 1.4f + rand.nextFloat() * 0.4f);
            }
        }

        /** The needles that hit now (all of them: those already flying when it ends). */
        private void hitDue(boolean all) {
            for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (!all && ticks < p.due) {
                    continue;
                }
                it.remove();
                LivingEntity target = p.target;
                if (target.isAlive() && target.getWorld() == player.getWorld()) {
                    HydroHelper.attackRapid(ctx, target, lerp(1.5f, 3));
                    ctx.addSkillExp(0.0006f);
                }
            }
        }

        /**
         * A needle (10B): a falling drop stops round the target, away from the player, 1.6 to 2.8 blocks off the side
         * of its body it hits (between its waist and its head), 9 to 52 degrees up; {where it forms, where it hits,
         * into what}.
         */
        private Vec3d[] needle(LivingEntity target, Vec3d point, Random rand) {
            Vec3d feet = player.getPos();
            Vec3d c = target != null ? target.getPos().add(0, target.getHeight() * 0.55, 0) : point;
            Vec3d fwd = new Vec3d(c.x - feet.x, 0, c.z - feet.z);
            if (fwd.lengthSquared() < 1e-6) {
                fwd = player.getRotationVec(1).multiply(1, 0, 1);
            }
            fwd = fwd.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : fwd.normalize();
            Vec3d back = fwd.multiply(-1), side = new Vec3d(-back.z, 0, back.x);
            Vec3d S = c.add(0, 2, 0), hit = c, into = fwd;
            for (int tries = 0; tries < 12; ++tries) {
                double th = Math.toRadians(10 + 340 * rand.nextDouble()), el = 0.15 + 0.75 * rand.nextDouble();
                Vec3d out = back.multiply(Math.cos(th)).add(side.multiply(Math.sin(th))).multiply(Math.cos(el))
                        .add(0, Math.sin(el), 0);
                if (target != null) {
                    double hw = target.getWidth() / 2, across = (rand.nextDouble() * 2 - 1) * hw * 0.7;
                    boolean alongX = Math.abs(out.x) > Math.abs(out.z);
                    double sx = Math.signum(alongX ? out.x : out.z);
                    double y = target.getY() + target.getHeight() * (0.46 + 0.51 * rand.nextDouble());
                    hit = alongX ? new Vec3d(target.getX() + sx * hw, y, target.getZ() + across) :
                            new Vec3d(target.getX() + across, y, target.getZ() + sx * hw);
                    into = alongX ? new Vec3d(-sx, 0, 0) : new Vec3d(0, 0, -sx);
                } else {
                    hit = point;
                    into = out.multiply(-1);
                }
                if (out.dotProduct(into.multiply(-1)) < 0.1) {
                    out = out.subtract(into.multiply(1.2)).normalize();
                }
                S = hit.add(out.multiply(1.6 + 1.2 * rand.nextDouble()));
                Vec3d rel = S.subtract(feet);
                if (Math.hypot(rel.x, rel.z) > 2.0 && rel.x * fwd.x + rel.z * fwd.z > 1.9) {
                    break;
                }
            }
            return new Vec3d[] { S, hit, into };
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void rb_end() {
            hitDue(true);
            if (started) {
                ctx.setCooldown((int) lerp(30, 15));
            }
        }

    }

}
