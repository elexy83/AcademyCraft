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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;

import java.util.List;

/**
 * Ray Barrage — Meltdowner level 4. Single keydown fires a concentrated ray; if a
 * Silbarn entity is hit it explodes into a wide scatter barrage (TODO: EntitySilbarn).
 * Otherwise fires a single strong ray at the primary entity target.
 *
 * Simplified: EntitySilbarn interaction omitted (entity not yet ported).
 *
 * Port of RayBarrage.scala (Forge 1.12.2).
 */
public class RayBarrage extends Skill {

    public static final RayBarrage INSTANCE = new RayBarrage();

    private RayBarrage() { super("ray_barrage", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new RBContext(p, this));
    }

    public static class RBContext extends Context<RayBarrage> {

        private static final String MSG_START    = "start";
        private static final String MSG_EFFECT   = "effect";
        private static final double RAY_DIST     = 20.0;

        public RBContext(PlayerEntity p, RayBarrage s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote())  sendToServer(MSG_START); });
            listen(MSG_START,   args -> { if (!isRemote()) s_execute();             });
        }

        private void s_execute() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float cp       = lerp(450, 380, exp);
            float overload = lerp(300, 140, exp);

            if (!CPData.get(player).perform(overload, cp)) { terminate(); return; }

            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(RAY_DIST));

            // Entity raycast
            Box searchBox = new Box(
                Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1
            );
            List<Entity> candidates = player.getWorld().getOtherEntities(player, searchBox,
                e -> e.isAlive() && !e.equals(player));
            Entity primary = null;
            double bestDSq = RAY_DIST * RAY_DIST;
            for (Entity e : candidates) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDSq) { bestDSq = dSq; primary = e; }
                }
            }

            AbilityContext ctx = AbilityContext.of(player, skill);
            if (primary != null) {
                // Direct hit: strong single-target damage + scatter AoE around hit
                ctx.attack(primary, lerp(25, 60, exp));
                Vec3d hitPos = primary.getPos();
                Box aoeBox = new Box(hitPos.x - 8, hitPos.y - 8, hitPos.z - 8,
                                     hitPos.x + 8, hitPos.y + 8, hitPos.z + 8);
                final Entity excluded = primary;
                List<Entity> aoe = player.getWorld().getOtherEntities(player, aoeBox,
                    e -> e.isAlive() && !e.equals(excluded));
                for (Entity e : aoe) ctx.attack(e, lerp(10, 18, exp));
            } else {
                // Miss: check block hit for endpoint, no entity to attack
                var bhr = player.getWorld().raycast(new RaycastContext(
                        start, end, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));
                // (visual only — no block damage for ray barrage)
            }

            AbilityData.get(player).addSkillExp(player, skill, 0.005f);
            CooldownData.of(player).set(skill, (int) lerp(100, 40, exp));
            sendToClient(MSG_EFFECT);
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
