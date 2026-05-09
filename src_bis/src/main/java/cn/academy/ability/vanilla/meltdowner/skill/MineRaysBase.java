package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Base for Mine Ray skill variants — sustained beam that destroys the block the player is looking at.
 * Subclasses configure range, harvest level, break speed, CP/overload costs, cooldown, and drops.
 *
 * Port of MineRaysBase.scala + MRContext (Forge 1.12.2).
 */
public abstract class MineRaysBase extends Skill {

    protected MineRaysBase(String name, int level) { super(name, level); }

    @Environment(EnvType.CLIENT)
    @Override
    public abstract void activate(ClientRuntime rt, int keyID);

    public abstract static class MRContext extends Context<MineRaysBase> {

        protected static final String MSG_PARTICLES = "particles";

        // Configuration — set by subclass constructor before any tick fires.
        protected float range;
        protected int   harvestLevel;
        protected float speed_l, speed_r;
        protected float cp_l, cp_r;
        protected float o_l, o_r;
        protected float cd_l, cd_r;
        protected float expIncr;

        // Server-side state
        private float exp;
        private float overloadKeep;
        private BlockPos targetPos    = null;
        private float hardnessLeft    = Float.MAX_VALUE;

        protected MRContext(PlayerEntity p, MineRaysBase s) {
            super(p, s);
        }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE,  args -> { if (!isRemote()) s_onStart();     });
            listen(MSG_KEYUP,      args -> { if (isRemote())  terminate();      });
            listen(MSG_KEYABORT,   args -> { if (isRemote())  terminate();      });
            listen(MSG_TICK,       args -> { if (!isRemote()) s_onTick();       });
            listen(MSG_TERMINATED, args -> { if (!isRemote()) s_onTerminate();  });
        }

        private void s_onStart() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            cpData.perform(lerp(o_l, o_r, exp), 0);
            overloadKeep = cpData.getOverload();
        }

        private void s_onTick() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CPData cpData = CPData.get(player);
            if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);
            if (!cpData.perform(0, lerp(cp_l, cp_r, exp))) { terminate(); return; }

            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(range));
            BlockHitResult hit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));

            if (hit.getType() == HitResult.Type.MISS) {
                targetPos    = null;
                hardnessLeft = Float.MAX_VALUE;
                return;
            }

            BlockPos pos = hit.getBlockPos();
            BlockState state = player.getWorld().getBlockState(pos);

            if (!pos.equals(targetPos)) {
                float hardness = state.getHardness(player.getWorld(), pos);
                if (hardness < 0 || state.isAir()) {
                    targetPos    = null;
                    hardnessLeft = Float.MAX_VALUE;
                } else {
                    targetPos    = pos;
                    hardnessLeft = hardness;
                }
            } else {
                hardnessLeft -= lerp(speed_l, speed_r, exp);
                if (hardnessLeft <= 0) {
                    onBlockBreak((ServerWorld) player.getWorld(), pos, state);
                    AbilityData.get(player).addSkillExp(player, skill, expIncr);
                    targetPos    = null;
                    hardnessLeft = Float.MAX_VALUE;
                } else {
                    sendToClient(MSG_PARTICLES, pos.getX() + "," + pos.getY() + "," + pos.getZ());
                }
            }
        }

        private void s_onTerminate() {
            exp = AbilityData.get(player).getSkillExp(skill);
            CooldownData.of(player).set(skill, (int) lerp(cd_l, cd_r, exp));
        }

        /** Break the block; subclasses override to customize drops (e.g. fortune). */
        protected void onBlockBreak(ServerWorld world, BlockPos pos, BlockState state) {
            Block.dropStacks(state, world, pos, null, player, ItemStack.EMPTY);
            world.removeBlock(pos, false);
        }

        protected static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
