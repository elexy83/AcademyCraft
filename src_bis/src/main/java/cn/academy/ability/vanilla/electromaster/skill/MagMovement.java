package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Magnetic Movement — Electromaster level 2.
 * On activate: raycast for a metal block or metallic entity within 25 blocks.
 * Hold key: accelerate player toward target (client-side velocity each tick).
 * Release: terminate; reset fall distance.
 *
 * Port of MagMovement.scala (Forge 1.12.2).
 * Simplified: server validates target; client-side smooth movement TODO.
 */
public class MagMovement extends Skill {

    public static final MagMovement INSTANCE = new MagMovement();

    private static final double ACCEL       = 0.08;
    private static final double MAX_DIST    = 25.0;

    public MagMovement() { super("mag_movement", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MovementContext(p, this));
    }

    public static class MovementContext extends Context<MagMovement> {

        private double targetX, targetY, targetZ;
        private boolean hasTarget = false;
        private double startX, startY, startZ;

        public MovementContext(PlayerEntity p, MagMovement s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> { g_onStart();                                        });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_onTick(); else c_onTick();       });
            listen(MSG_KEYUP,      args -> { if (isRemote())  terminate();                       });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();                       });
            listen(MSG_TERMINATED, args -> { if (!isRemote()) s_onEnd();                         });
        }

        private void g_onStart() {
            startX = player.getX();
            startY = player.getY();
            startZ = player.getZ();

            float exp      = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(60, 30, exp);
            CPData.get(player).perform(overload, 0);

            // Raycast for metal target
            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(MAX_DIST));

            // First try entity raycast
            Box box = new Box(
                Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1
            );
            List<Entity> entities = player.getWorld().getOtherEntities(player, box, e -> e.isAlive() && CatElectromaster.isEntityMetallic(e));
            for (Entity e : entities) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    targetX = e.getX(); targetY = e.getY() + e.getEyeHeight(e.getPose()); targetZ = e.getZ();
                    hasTarget = true;
                    break;
                }
            }

            // Then try block raycast
            if (!hasTarget) {
                BlockHitResult bhr = player.getWorld().raycast(new RaycastContext(
                        start, end, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));
                if (bhr.getType() != HitResult.Type.MISS) {
                    BlockPos bp = bhr.getBlockPos();
                    BlockState bs = player.getWorld().getBlockState(bp);
                    float skillExp = AbilityData.get(player).getSkillExp(skill);
                    boolean isWeakMetal = CatElectromaster.isWeakMetalBlock(bs.getBlock());
                    boolean isMetal     = CatElectromaster.isMetalBlock(bs.getBlock());
                    if ((skillExp >= 0.6f && (isWeakMetal || isMetal)) || (skillExp < 0.6f && isMetal)) {
                        Vec3d hp = bhr.getPos();
                        targetX = hp.x; targetY = hp.y; targetZ = hp.z;
                        hasTarget = true;
                    }
                }
            }

            if (!hasTarget) terminate();
        }

        private void s_onTick() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            float cp  = lerp(15, 8, exp);
            if (!CPData.get(player).perform(0, cp)) terminate();
        }

        private void c_onTick() {
            if (!hasTarget) return;
            // Pull player toward target with velocity ACCEL
            double dx = targetX - player.getX();
            double dy = targetY - player.getY();
            double dz = targetZ - player.getZ();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < 1.5) { terminate(); return; }
            Vec3d vel  = player.getVelocity();
            double nvx = Math.min(vel.x + (dx / dist) * ACCEL, 1.0);
            double nvy = Math.min(vel.y + (dy / dist) * ACCEL, 1.0);
            double nvz = Math.min(vel.z + (dz / dist) * ACCEL, 1.0);
            player.setVelocity(nvx, nvy, nvz);
            player.velocityModified = true;
        }

        private void s_onEnd() {
            float exp  = AbilityData.get(player).getSkillExp(skill);
            double dist = Math.sqrt(
                (player.getX() - startX) * (player.getX() - startX) +
                (player.getY() - startY) * (player.getY() - startY) +
                (player.getZ() - startZ) * (player.getZ() - startZ));
            float expIncr = (float) Math.max(0.005, 0.0011 * dist);
            AbilityData.get(player).addSkillExp(player, skill, expIncr);
            player.fallDistance = 0;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
