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
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Directed Blastwave — VecManip level 3.
 * Charge by holding 6–50 ticks; release fires a punch-range shockwave (4 blocks).
 * Damages and knocks back entities in a 3-block radius at impact. Breaks blocks at exp=1.
 *
 * Port of DirectedBlastwave.scala (Forge 1.12.2).
 * Simplified: WaveEffect client visual not ported; entity drop items skip.
 *
 * Parameters:
 *   consumption = lerp(160, 200, exp)
 *   overload    = lerp(50, 30, exp)
 *   damage      = lerp(10, 25, exp)
 *   cooldown    = lerp(80, 50, exp)
 *   breakHardness at exp=1: 55
 *   breakProb   = lerp(0.5, 0.8, exp)
 */
public class DirectedBlastwave extends Skill {

    public static final DirectedBlastwave INSTANCE = new DirectedBlastwave();

    private static final int MIN_TICKS          = 6;
    private static final int MAX_ACCEPTED_TICKS = 50;
    private static final int MAX_TOLERANT_TICKS = 200;

    private DirectedBlastwave() { super("dir_blast", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new DBContext(p, this));
    }

    public static class DBContext extends Context<DirectedBlastwave> {

        private static final String MSG_PERFORM = "perform";

        private int ticks = 0;

        public DBContext(PlayerEntity p, DirectedBlastwave s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYTICK,  args -> { if (isRemote()) { ticks++; if (ticks >= MAX_TOLERANT_TICKS) terminate(); } });
            listen(MSG_KEYUP,    args -> {
                if (isRemote()) {
                    if (ticks > MIN_TICKS && ticks < MAX_ACCEPTED_TICKS) sendToServer(MSG_PERFORM);
                    else terminate();
                }
            });
            listen(MSG_KEYABORT, args -> { if (isRemote()) terminate(); });
            listen(MSG_PERFORM,  args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp         = AbilityData.get(player).getSkillExp(skill);
            float consumption = lerp(160, 200, exp);
            float overload    = lerp(50, 30, exp);

            if (!CPData.get(player).perform(overload, consumption)) {
                terminate();
                return;
            }

            float damage    = lerp(10, 25, exp);
            float breakProb = lerp(0.5f, 0.8f, exp);

            // Raycast 4 blocks for impact position
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).normalize().multiply(4));

            // Block check
            HitResult blockHit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));

            Vec3d impactPos;
            if (blockHit.getType() != HitResult.Type.MISS) {
                impactPos = blockHit.getPos();
            } else {
                // Entity check
                Box box = new Box(
                        Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                        Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1);
                List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                        e -> e.isAlive() && e instanceof LivingEntity);
                double bestDSq = 4.0 * 4.0;
                Vec3d  bestHit = null;
                for (Entity e : candidates) {
                    Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                    if (hit != null) {
                        double dSq = start.squaredDistanceTo(hit);
                        if (dSq < bestDSq) { bestDSq = dSq; bestHit = hit; }
                    }
                }
                impactPos = bestHit != null ? bestHit : end;
            }

            // Damage and knock back entities within radius 3
            double ix = impactPos.x, iy = impactPos.y, iz = impactPos.z;
            Box aoe = new Box(ix - 3, iy - 3, iz - 3, ix + 3, iy + 3, iz + 3);
            List<Entity> targets = player.getWorld().getOtherEntities(player, aoe,
                    e -> e.isAlive() && e instanceof LivingEntity);

            AbilityContext ctx = AbilityContext.of(player, skill);
            boolean effective = false;
            for (Entity e : targets) {
                ctx.attack(e, damage);
                knockback(e, impactPos);
                effective = true;
            }

            // Break blocks (only at max exp, hardness ≤ 55)
            if (exp >= 1.0f && skill.shouldDestroyBlocks()) {
                int bx = (int) Math.round(ix), by = (int) Math.round(iy), bz = (int) Math.round(iz);
                for (int i = bx - 3; i < bx + 3; i++)
                for (int j = by - 3; j < by + 3; j++)
                for (int k = bz - 3; k < bz + 3; k++) {
                    int dx = i - bx, dy = j - by, dz = k - bz;
                    if (dx*dx + dy*dy + dz*dz > 6) continue;
                    if (Math.random() >= breakProb) continue;
                    BlockPos bp = new BlockPos(i, j, k);
                    BlockState bs = player.getWorld().getBlockState(bp);
                    if (bs.isAir()) continue;
                    float hardness = bs.getHardness(player.getWorld(), bp);
                    if (hardness >= 0 && hardness <= 55) {
                        player.getWorld().removeBlock(bp, true);
                    }
                }
            }

            AbilityData.get(player).addSkillExp(player, skill, effective ? 0.0025f : 0.0012f);
            CooldownData.of(player).set(skill, (int) lerp(80, 50, exp));
            terminate();
        }

        private void knockback(Entity target, Vec3d impactPos) {
            Vec3d playerHead = player.getEyePos();
            Vec3d targHead   = target.getEyePos();
            Vec3d delta      = playerHead.subtract(targHead).normalize();
            delta = new Vec3d(delta.x, delta.y - 0.4, delta.z).normalize();
            target.setPos(target.getX(), target.getY() + 0.1, target.getZ());
            target.setVelocity(-delta.x * 1.2, -delta.y * 1.2, -delta.z * 1.2);
            target.velocityModified = true;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
