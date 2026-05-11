package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Arc Generation — Electromaster level 1. Raycast electric arc.
 * Port of ArcGen.java (Forge 1.12.2).
 *
 * Per-use:
 *  - Overload: lerp(18, 11, exp)   CP: lerp(30, 70, exp)
 *  - Damage:   lerp(5, 9, exp)     Range: lerp(6, 15, exp)
 *  - Ignite chance (block hit): lerp(0, 0.6, exp)
 *  - ExpIncr: 0.0048–0.0072 (entity hit) / 0.0018–0.0027 (block hit)
 */
public class ArcGen extends Skill {

    public static final ArcGen INSTANCE = new ArcGen();

    public ArcGen() { super("arc_gen", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, player -> new ArcGenContext(player, this));
    }

    public static class ArcGenContext extends Context<ArcGen> {

        static final String MSG_PERFORM = "perform";
        static final String MSG_EFFECT  = "effect";

        public ArcGenContext(PlayerEntity player, ArcGen skill) { super(player, skill); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> {
                if (isRemote()) sendToServer(MSG_PERFORM);
            });
            listen(MSG_PERFORM, args -> {
                if (!isRemote()) s_perform();
            });
            listen(MSG_EFFECT, args -> {
                if (isRemote()) {
                    float range = (Float) args[0];
                    cn.academy.entity.EntityArc arc = new cn.academy.entity.EntityArc(
                            cn.academy.entity.ACEntities.ARC, player);
                    arc.length = range;
                    player.getWorld().spawnEntity(arc);
                }
            });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(18, 11, exp);
            float cp       = lerp(30, 70, exp);
            float damage   = lerp(5, 9, exp);
            float range    = lerp(6, 15, exp);
            float igniteP  = lerp(0, 0.6f, exp);
            double fishP   = exp > 0.5f ? 0.1 : 0;

            if (!CPData.get(player).perform(overload, cp)) {
                terminate();
                return;
            }

            ServerWorld world = (ServerWorld) player.getWorld();
            HitResult result  = raycastLiving(player, range);
            sendToClient(MSG_EFFECT, range);

            if (result != null) {
                float expIncr;
                if (result instanceof EntityHitResult ehr) {
                    cn.academy.ability.AbilityContext.of(player, skill).attack(ehr.getEntity(), damage);
                    expIncr = lerp(0.0048f, 0.0072f, exp);
                } else {
                    BlockHitResult bhr = (BlockHitResult) result;
                    BlockPos pos = bhr.getBlockPos();
                    if (world.getBlockState(pos).getBlock() == Blocks.WATER) {
                        if (Math.random() < fishP) {
                            world.spawnEntity(new ItemEntity(world,
                                    bhr.getPos().x, bhr.getPos().y, bhr.getPos().z,
                                    new ItemStack(Items.COOKED_COD)));
                        }
                    } else if (Math.random() < igniteP) {
                        BlockPos above = pos.up();
                        if (world.isAir(above))
                            world.setBlockState(above, Blocks.FIRE.getDefaultState());
                    }
                    expIncr = lerp(0.0018f, 0.0027f, exp);
                }
                AbilityData.get(player).addSkillExp(player, skill, expIncr);
            }

            CooldownData.of(player).set(skill, (int) lerp(15, 5, exp));
            terminate();
        }

        /** Raycast against entities first, then blocks. Returns closest hit within range. */
        private static HitResult raycastLiving(PlayerEntity player, float range) {
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(range));

            // Check entities in a bounding box
            Box box = new Box(start.x, start.y, start.z, end.x, end.y, end.z).expand(1.0);
            List<Entity> entities = player.getWorld().getOtherEntities(player, box,
                    e -> !e.equals(player) && e.isAlive());
            double bestDistSq = range * range;
            EntityHitResult bestEntity = null;
            for (Entity e : entities) {
                Vec3d hit = e.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    double dSq = start.squaredDistanceTo(hit);
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        bestEntity = new EntityHitResult(e, hit);
                    }
                }
            }

            // Block raycast
            BlockHitResult blockHit = player.getWorld().raycast(
                    new RaycastContext(start, end,
                            RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.ANY, player));

            if (bestEntity != null) {
                if (blockHit.getType() != HitResult.Type.MISS) {
                    double bDSq = start.squaredDistanceTo(blockHit.getPos());
                    if (bestDistSq <= bDSq) return bestEntity;
                    return blockHit;
                }
                return bestEntity;
            }
            return blockHit.getType() == HitResult.Type.MISS ? null : blockHit;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
