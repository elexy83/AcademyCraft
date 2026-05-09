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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Groundshock — VecManip level 1.
 * Hold ≥5 ticks, release on ground → forward shockwave sweep:
 *   alters blocks (stone→cobblestone, grass→dirt) and launches entities upward.
 *
 * Port of Groundshock.scala (Forge 1.12.2).
 * Simplified: client-side camera tilt and particle effects not ported.
 *
 * Parameters:
 *   initEnergy  = lerp(60, 120, exp)
 *   damage      = lerp(4, 6, exp)
 *   consumption = lerp(80, 150, exp)
 *   overload    = lerp(15, 10, exp)
 *   maxIter     = (int) lerp(10, 25, exp)
 *   cooldown    = (int) lerp(80, 40, exp)
 *   ySpeed      ≈ 0.75 * lerp(0.8, 1.3, exp)
 *   groundBreakProb = 0.3
 */
public class Groundshock extends Skill {

    public static final Groundshock INSTANCE = new Groundshock();

    private Groundshock() { super("ground_shock", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new GSContext(p, this));
    }

    public static class GSContext extends Context<Groundshock> {

        private static final String MSG_PERFORM = "perform";

        private int ticks = 0;

        public GSContext(PlayerEntity p, Groundshock s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYTICK,  args -> { if (isRemote()) ticks++; });
            listen(MSG_KEYUP,    args -> { if (isRemote()) { if (ticks >= 5) sendToServer(MSG_PERFORM); else terminate(); } });
            listen(MSG_KEYABORT, args -> { if (isRemote()) terminate(); });
            listen(MSG_PERFORM,  args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp         = AbilityData.get(player).getSkillExp(skill);
            float consumption = lerp(80, 150, exp);
            float overload    = lerp(15, 10, exp);

            if (!player.isOnGround() || !CPData.get(player).perform(overload, consumption)) {
                terminate();
                return;
            }

            double initEnergy = lerp(60, 120, exp);
            float  damage     = lerp(4, 6, exp);
            int    maxIter    = (int) lerp(10, 25, exp);
            float  ySpeed     = 0.75f * lerp(0.8f, 1.3f, exp);
            AbilityContext ctx = AbilityContext.of(player, skill);

            Vec3d look = player.getRotationVec(1.0f).normalize();
            double lxzLen = Math.sqrt(look.x * look.x + look.z * look.z);
            double planeDx = lxzLen > 1e-6 ? look.x / lxzLen : 1;
            double planeDz = lxzLen > 1e-6 ? look.z / lxzLen : 0;
            // 90° perpendicular in XZ plane: (lz, 0, -lx)
            double perpX = planeDz;
            double perpZ = -planeDx;

            // Plotter start: one block ahead at ground level
            double walkX = Math.floor(player.getX()) + planeDx;
            int    walkY = (int) Math.floor(player.getY()) - 1;
            double walkZ = Math.floor(player.getZ()) + planeDz;

            // delta offsets (center, ±perp, ±2perp) with corresponding probabilities
            double[] dX   = {0, perpX, -perpX, 2 * perpX, -2 * perpX};
            double[] dZ   = {0, perpZ, -perpZ, 2 * perpZ, -2 * perpZ};
            double[] prob = {1.0, 0.7, 0.7, 0.3, 0.3};

            Set<BlockPos> visitedBlocks   = new HashSet<>();
            Set<Entity>   visitedEntities = new HashSet<>();
            double energy = initEnergy;

            for (int i = 0; i < maxIter && energy > 0; i++) {
                int cx = (int) Math.floor(walkX);
                int cz = (int) Math.floor(walkZ);

                for (int j = 0; j < dX.length; j++) {
                    if (Math.random() > prob[j]) continue;

                    int px = (int) Math.floor(cx + dX[j]);
                    int pz = (int) Math.floor(cz + dZ[j]);
                    BlockPos pos   = new BlockPos(px, walkY, pz);
                    BlockState state = player.getWorld().getBlockState(pos);

                    if (!state.isAir() && state.getFluidState().isEmpty() && !visitedBlocks.contains(pos)) {
                        visitedBlocks.add(pos);

                        if (state.isOf(Blocks.STONE)) {
                            player.getWorld().setBlockState(pos, Blocks.COBBLESTONE.getDefaultState());
                            energy -= 0.4;
                        } else if (state.isOf(Blocks.GRASS_BLOCK)) {
                            player.getWorld().setBlockState(pos, Blocks.DIRT.getDefaultState());
                            energy -= 0.2;
                        } else if (state.isOf(Blocks.FARMLAND)) {
                            energy -= 0.1;
                        } else {
                            energy -= 0.5;
                        }

                        // Random block break at center column
                        if (Math.random() < 0.3) {
                            BlockPos center = new BlockPos(cx, walkY, cz);
                            BlockState cs   = player.getWorld().getBlockState(center);
                            if (!cs.isAir() && cs.getFluidState().isEmpty()) {
                                float h = cs.getHardness(player.getWorld(), center);
                                if (h >= 0 && energy >= h) {
                                    energy -= h;
                                    player.getWorld().removeBlock(center, false);
                                }
                            }
                        }

                        // Hit nearby entities
                        Box aabb = new Box(px - 0.2, walkY - 0.2, pz - 0.2,
                                           px + 1.4, walkY + 2.2, pz + 1.4);
                        List<Entity> near = player.getWorld().getOtherEntities(player, aabb,
                                e -> e.isAlive() && e instanceof LivingEntity);
                        for (Entity e : near) {
                            if (visitedEntities.add(e)) {
                                energy -= 1;
                                ctx.attack(e, damage);
                                e.setVelocity(e.getVelocity().x, ySpeed, e.getVelocity().z);
                                e.velocityModified = true;
                                AbilityData.get(player).addSkillExp(player, skill, 0.002f);
                            }
                        }
                    }

                    // Break 3 blocks upward from center column
                    for (int d = 1; d <= 3; d++) {
                        BlockPos up = new BlockPos(cx, walkY + d, cz);
                        BlockState us = player.getWorld().getBlockState(up);
                        if (!us.isAir() && us.getFluidState().isEmpty()) {
                            float h = us.getHardness(player.getWorld(), up);
                            if (h >= 0 && energy >= h) {
                                energy -= h;
                                player.getWorld().removeBlock(up, false);
                            }
                        }
                    }
                }

                walkX += planeDx;
                walkZ += planeDz;
            }

            // At max exp: AoE break soft blocks (hardness ≤ 0.6) around player
            if (exp >= 1.0f) {
                int x0 = (int) player.getX(), y0 = (int) player.getY(), z0 = (int) player.getZ();
                for (int x = x0 - 5; x < x0 + 5; x++)
                for (int y = y0 - 1; y < y0 + 1; y++)
                for (int z = z0 - 5; z < z0 + 5; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState bs = player.getWorld().getBlockState(p);
                    float h = bs.getHardness(player.getWorld(), p);
                    if (!bs.isAir() && h >= 0 && h <= 0.6f)
                        player.getWorld().removeBlock(p, true);
                }
            }

            AbilityData.get(player).addSkillExp(player, skill, 0.001f);
            CooldownData.of(player).set(skill, (int) lerp(80, 40, exp));
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
