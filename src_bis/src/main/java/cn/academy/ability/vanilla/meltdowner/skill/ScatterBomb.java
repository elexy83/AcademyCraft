package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.entity.EntityMdBall;
import cn.academy.entity.ACEntities;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Scatter Bomb — Meltdowner level 2.
 * Hold key: orbiting meltdowner balls accumulate (one per 10 ticks from tick 20, max 6).
 * Release: each ball fires a ray toward a scattered destination and is destroyed.
 * At exp>0.5 some balls auto-target the nearest living entity.
 *
 * Port of ScatterBomb.scala (Forge 1.12.2).
 */
public class ScatterBomb extends Skill {

    public static final ScatterBomb INSTANCE = new ScatterBomb();

    private ScatterBomb() { super("scatter_bomb", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new SBContext(p, this));
    }

    public static class SBContext extends Context<ScatterBomb> {

        private static final int MAX_TICKS = 80;
        private static final int SPAWN_MOD = 10;
        private static final int SPAWN_START = 20;
        private static final double RAY_RANGE = 15.0;

        private final List<EntityMdBall> balls = new ArrayList<>();
        private int   ticks = 0;
        private float exp   = 0f;
        private float overloadKeep = 0f;

        public SBContext(PlayerEntity p, ScatterBomb s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> { if (!isRemote()) s_onStart();     });
            listen(MSG_KEYUP,      args -> { if (isRemote())  terminate();     });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();     });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_tick();        });
            listen(MSG_TERMINATED, args -> { if (!isRemote()) s_onEnd();       });
        }

        private void s_onStart() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            cpData.perform(lerp(80, 60, exp), 0);
            overloadKeep = cpData.getOverload();
        }

        private void s_tick() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);
            ticks++;

            if (ticks <= MAX_TICKS) {
                if (ticks >= SPAWN_START && ticks % SPAWN_MOD == 0) {
                    EntityMdBall ball = new EntityMdBall(ACEntities.MD_BALL, player);
                    player.getWorld().spawnEntity(ball);
                    balls.add(ball);
                }
                float cp = lerp(3, 6, exp);
                if (!cpData.perform(0, cp)) terminate();
            }

            // Force-terminate and deal self-damage after 200 ticks
            if (ticks == 200) {
                player.damage(player.getDamageSources().playerAttack(player), 6);
                terminate();
            }
        }

        private void s_onEnd() {
            exp = AbilityData.get(player).getSkillExp(skill);

            // Collect auto-targets at exp > 0.5
            List<Entity> autoTargets = new ArrayList<>();
            int autoCount = 0;
            if (exp > 0.5f) {
                Box range = player.getBoundingBox().expand(5);
                autoTargets = player.getWorld().getOtherEntities(player, range,
                    e -> e.isAlive() && e instanceof LivingEntity);
                autoCount = (int)(balls.size() * exp);
            }

            AbilityContext ctx = AbilityContext.of(player, skill);
            for (EntityMdBall ball : balls) {
                Vec3d dest;
                if (autoCount > 0 && !autoTargets.isEmpty()) {
                    Entity t = autoTargets.get(player.getRandom().nextInt(autoTargets.size()));
                    dest = t.getEyePos();
                    autoCount--;
                } else {
                    dest = newDest();
                }

                // Raycast from ball toward destination
                Vec3d from = ball.getEyePos();
                Box searchBox = new Box(
                    Math.min(from.x, dest.x) - 1, Math.min(from.y, dest.y) - 1, Math.min(from.z, dest.z) - 1,
                    Math.max(from.x, dest.x) + 1, Math.max(from.y, dest.y) + 1, Math.max(from.z, dest.z) + 1
                );
                List<Entity> candidates = player.getWorld().getOtherEntities(player, searchBox,
                    e -> e.isAlive() && !(e instanceof EntityMdBall));
                for (Entity target : candidates) {
                    Vec3d hit = target.getBoundingBox().expand(0.3).raycast(from, dest).orElse(null);
                    if (hit != null) {
                        ctx.attack(target, lerp(5, 9, exp));
                        break;
                    }
                }
                ball.discard();
            }

            AbilityData.get(player).addSkillExp(player, skill, 0.001f * balls.size());
            balls.clear();
        }

        /** Random destination in a ±12.5° cone around the player's look direction. */
        private Vec3d newDest() {
            Vec3d look = player.getRotationVec(1.0f).normalize();
            double baseYaw   = Math.atan2(-look.x, look.z);
            double basePitch = Math.asin(Math.max(-1, Math.min(1, -look.y)));
            double yaw   = baseYaw   + Math.toRadians((player.getRandom().nextFloat() - 0.5f) * 25f);
            double pitch = basePitch + Math.toRadians((player.getRandom().nextFloat() - 0.5f) * 25f);
            Vec3d dir = new Vec3d(
                -Math.sin(yaw) * Math.cos(pitch),
                 -Math.sin(pitch),
                 Math.cos(yaw) * Math.cos(pitch)
            ).normalize();
            return player.getEyePos().add(dir.multiply(RAY_RANGE));
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
