package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Directed Shock — VecManip level 1.
 * Short-range directional punch (3 blocks). Charge by holding 6–50 ticks.
 * Release: consume CP, hit entity, knock it away from the player.
 *
 * Port of DirectedShock.scala (Forge 1.12.2).
 *
 * Parameters:
 *   charge range: 6 – 50 ticks (tolerant to 200)
 *   cp       = lerp(50, 100, exp)
 *   overload = lerp(18, 12, exp)
 *   damage   = lerp(7, 15, exp)
 *   cooldown = lerp(60, 20, exp)
 *   range    = 3 blocks
 */
public class DirectedShock extends Skill {

    public static final DirectedShock INSTANCE = new DirectedShock();

    private static final int MIN_TICKS          = 6;
    private static final int MAX_ACCEPTED_TICKS = 50;
    private static final int MAX_TOLERANT_TICKS = 200;

    private DirectedShock() { super("dir_shock", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ShockContext(p, this));
    }

    public static class ShockContext extends Context<DirectedShock> {

        private static final String MSG_PERFORM = "perform";

        private int ticks = 0;

        public ShockContext(PlayerEntity p, DirectedShock s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYTICK,  args -> { if (isRemote()) { ticks++; if (ticks >= MAX_TOLERANT_TICKS) terminate(); } });
            listen(MSG_KEYUP,    args -> { if (isRemote()) { if (ticks > MIN_TICKS && ticks < MAX_ACCEPTED_TICKS) sendToServer(MSG_PERFORM); else terminate(); } });
            listen(MSG_KEYABORT, args -> { if (isRemote())  terminate(); });
            listen(MSG_PERFORM,  args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float cp       = lerp(50, 100, exp);
            float overload = lerp(18, 12, exp);
            float damage   = lerp(7, 15, exp);

            if (CPData.get(player).perform(overload, cp)) {
                Entity target = raycastEntity(3.0);
                if (target != null) {
                    AbilityContext ctx = AbilityContext.of(player, skill);
                    ctx.attack(target, damage);
                    knockback(target, exp);
                    AbilityData.get(player).addSkillExp(player, skill, 0.0035f);
                    CooldownData.of(player).set(skill, (int) lerp(60, 20, exp));
                } else {
                    AbilityData.get(player).addSkillExp(player, skill, 0.0010f);
                    CooldownData.of(player).set(skill, (int) lerp(60, 20, exp));
                }
            }
            terminate();
        }

        private void knockback(Entity target, float exp) {
            if (exp < 0.25f) return;
            Vec3d playerHead = player.getEyePos();
            Vec3d targHead   = target.getEyePos();
            Vec3d delta = playerHead.subtract(targHead).normalize();
            delta = new Vec3d(delta.x, delta.y - 0.6, delta.z).normalize();
            target.setPos(target.getX(), target.getY() + 0.1, target.getZ());
            target.setVelocity(-delta.x * 0.7, -delta.y * 0.7, -delta.z * 0.7);
            target.velocityModified = true;
        }

        private Entity raycastEntity(double range) {
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).normalize().multiply(range));
            Box box = new Box(
                    Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                    Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof LivingEntity && !e.equals(player));
            double bestDSq = range * range;
            Entity best = null;
            for (Entity e : candidates) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDSq) { bestDSq = dSq; best = e; }
                }
            }
            return best;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
