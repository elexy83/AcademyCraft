package cn.academy.ability.vanilla.meltdowner.skill;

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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Jet Engine — Meltdowner level 4. Hold to aim at a destination (up to 12 blocks),
 * release to instantly dash there. Entities along the dash path take damage.
 *
 * Port of JetEngine.scala (Forge 1.12.2).
 * Simplified: smooth lerp movement replaced with instant server-side teleport.
 */
public class JetEngine extends Skill {

    public static final JetEngine INSTANCE = new JetEngine();

    private JetEngine() { super("jet_engine", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new JEContext(p, this));
    }

    public static class JEContext extends Context<JetEngine> {

        private static final String MSG_MARK_END = "mark_end";
        private static final double DASH_RANGE   = 12.0;

        public JEContext(PlayerEntity p, JetEngine s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK,     args -> { if (!isRemote()) s_tick();        });
            listen(MSG_KEYUP,    args -> { if (isRemote())  sendToServer(MSG_MARK_END); });
            listen(MSG_KEYABORT, args -> { if (isRemote())  terminate();     });
            listen(MSG_MARK_END, args -> { if (!isRemote()) s_onEnd();       });
        }

        private void s_tick() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            float consumption = lerp(170, 140, exp);
            if (!CPData.get(player).canPerform(consumption)) terminate();
        }

        private void s_onEnd() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float cp       = lerp(170, 140, exp);
            float overload = lerp(60, 50, exp);

            if (CPData.get(player).perform(overload, cp)) {
                Vec3d dest = getDest();

                // Damage entities along the dash path
                float dashDmg = lerp(7, 20, exp);
                damageAlongPath(player.getPos(), dest, dashDmg);

                // Instant teleport
                player.teleport(dest.x, dest.y, dest.z, false);
                player.fallDistance = 0;
                if (player.hasVehicle()) player.stopRiding();

                AbilityData.get(player).addSkillExp(player, skill, 0.004f);
                CooldownData.of(player).set(skill, (int) lerp(60, 30, exp));
                sendToClient(MSG_MARK_END);
            } else {
                sendToClient(MSG_MARK_END);
            }
            terminate();
        }

        /** Raycast 12 blocks forward; return block surface or end of range. */
        private Vec3d getDest() {
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(DASH_RANGE));
            BlockHitResult hit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3d hp = hit.getPos();
                Vec3d dir = player.getRotationVec(1.0f).normalize();
                return hp.subtract(dir.multiply(0.5));
            }
            return end;
        }

        private void damageAlongPath(Vec3d from, Vec3d to, float damage) {
            Box box = new Box(
                Math.min(from.x, to.x) - 1, Math.min(from.y, to.y) - 1, Math.min(from.z, to.z) - 1,
                Math.max(from.x, to.x) + 1, Math.max(from.y, to.y) + 1, Math.max(from.z, to.z) + 1
            );
            List<Entity> nearby = player.getWorld().getOtherEntities(player, box,
                e -> e.isAlive() && e instanceof LivingEntity);
            AbilityContext ctx = AbilityContext.of(player, skill);
            for (Entity e : nearby) {
                // Only hit if entity is actually on the path
                Vec3d hit = e.getBoundingBox().expand(0.5).raycast(from, to).orElse(null);
                if (hit != null) ctx.attack(e, damage);
            }
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
