package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Magnetic Manipulation — Electromaster level 3.
 * Picks up a nearby metal block (from hand or world) then hurls it at a look target.
 *
 * Port of MagManip.java (Forge 1.12.2).
 * Simplified: MagManipEntityBlock (floating block entity) not yet ported;
 *   AoE damage computed directly at impact point instead of via entity physics.
 *
 * Original behaviour:
 *   - s_madeAlive: consume held metal block OR pick up raycasted metal block,
 *     spawn MagManipEntityBlock that floats 2 m in front of player.
 *   - s_tick: keep entity updated to player look direction.
 *   - s_perform (keyup): launch entity toward look target, deal damage on impact.
 */
public class MagManip extends Skill {

    public static final MagManip INSTANCE = new MagManip();

    public MagManip() { super("mag_manip", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MagManipContext(p, this));
    }

    public static class MagManipContext extends Context<MagManip> {

        private static final String MSG_PERFORM = "perform";

        private boolean hasTarget = false;

        public MagManipContext(PlayerEntity p, MagManip s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_madeAlive(); });
            listen(MSG_KEYUP,     args -> { if (isRemote())  sendToServer(MSG_PERFORM); });
            listen(MSG_KEYABORT,  args -> { if (isRemote())  terminate(); });
            listen(MSG_PERFORM,   args -> { if (!isRemote()) s_perform(); });
        }

        private void s_madeAlive() {
            float exp = AbilityData.get(player).getSkillExp(skill);

            // Try held metal block in main hand
            ItemStack held = player.getMainHandStack();
            if (!held.isEmpty() && held.getItem() instanceof BlockItem bi
                    && CatElectromaster.isMetalBlock(bi.getBlock())) {
                if (!player.getAbilities().creativeMode) held.decrement(1);
                hasTarget = true;
                CPData.get(player).perform(lerp(35, 20, exp), 0);
                return;
            }

            // Raycast for a metal block in the world (up to 10 blocks)
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).normalize().multiply(10));
            BlockHitResult bhr = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            if (bhr.getType() != HitResult.Type.MISS) {
                BlockPos bp = bhr.getBlockPos();
                BlockState bs = player.getWorld().getBlockState(bp);
                if (CatElectromaster.isMetalBlock(bs.getBlock())) {
                    player.getWorld().removeBlock(bp, false);
                    hasTarget = true;
                    CPData.get(player).perform(lerp(35, 20, exp), 0);
                    return;
                }
            }

            terminate();
        }

        private void s_perform() {
            if (!hasTarget) { terminate(); return; }

            float exp      = AbilityData.get(player).getSkillExp(skill);
            float cp       = lerp(140, 270, exp);
            float overload = lerp(35, 20, exp);
            float damage   = lerp(8, 15, exp);

            if (CPData.get(player).perform(overload, cp)) {
                // Find impact point along look direction (up to 20 blocks)
                Vec3d start  = player.getEyePos();
                Vec3d end    = start.add(player.getRotationVec(1.0f).normalize().multiply(20));
                BlockHitResult bhr = player.getWorld().raycast(new RaycastContext(
                        start, end, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));
                Vec3d impact = bhr.getType() != HitResult.Type.MISS ? bhr.getPos() : end;

                // AoE impact damage around hit point (simulates block collision)
                double hitRange = 2.5;
                AbilityContext ctx = AbilityContext.of(player, skill);
                Box box = new Box(
                        impact.x - hitRange, impact.y - hitRange, impact.z - hitRange,
                        impact.x + hitRange, impact.y + hitRange, impact.z + hitRange);
                List<Entity> targets = player.getWorld().getOtherEntities(player, box,
                        e -> e.isAlive() && e instanceof LivingEntity);
                for (Entity e : targets) {
                    double dist = impact.distanceTo(e.getPos());
                    float factor = 1.0f - (float)(dist / (hitRange * 1.5));
                    if (factor > 0) ctx.attack(e, damage * factor);
                }

                AbilityData.get(player).addSkillExp(player, skill, 0.005f);
                CooldownData.of(player).set(skill, (int) lerp(60, 40, exp));
            }
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
