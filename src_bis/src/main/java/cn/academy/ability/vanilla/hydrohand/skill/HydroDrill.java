package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.event.BlockDestroyEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.ForgeHooks;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Hydro Drill (Hydro Hand, level 4): while the key is held, a serpent becomes a drill of water that mines the aimed
 * block, like Meltdowner's mine rays (MRContext): any block a diamond pickaxe harvests, dropping its items.
 */
public class HydroDrill extends Skill {

    public static final HydroDrill INSTANCE = new HydroDrill();

    /** The harvest level of a diamond pickaxe. */
    private static final int HARVEST_LEVEL = 3;

    private HydroDrill() {
        super("hydro_drill", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** The range of the drill, also used by the rendering. */
    public static float range(float exp) {
        return 5 + 4 * exp;
    }

    public static class Ctx extends HydroContext.Hold<HydroDrill> {

        private BlockPos mining;
        private float hardness, hardnessLeft;
        private int ticks, warm = -1;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void hd_start() {
            if (!HydroHelper.checkSerpents(player, 1) || !consume(lerp(30, 18), 0) || !reserve(1)) {
                terminate();
                return;
            }
            data().setDrill(true);
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void hd_tick() {
            if (gen < 0) {
                return;
            }
            if (!serpentsAlive() || !consume(0, lerp(0.9f, 0.5f))) {
                terminate();
                return;
            }
            if (ticks++ % 20 == 0) {
                HydroHelper.play(player, HydroSounds.BUBBLES, 0.6f, 1.6f);
            }
            World world = player.getWorld();
            RayTraceResult result = Raytrace.traceLiving(player, range(exp()), EntitySelectors.nothing());
            if (warm < 0) {
                // the current flies there first (9A, 7 blocks a second): it bites when it arrives
                double d = result != null && result.typeOfHit == RayTraceResult.Type.BLOCK ?
                        player.getEyePos().distanceTo(result.hitVec) : range(exp());
                warm = (int) Math.round(20 * (0.25 + d / 7));
            }
            if (ticks <= warm) {
                return;
            }
            if (result == null || result.typeOfHit != RayTraceResult.Type.BLOCK) {
                stopMining();
                return;
            }
            BlockPos pos = result.getBlockPos();
            if (!pos.equals(mining)) {
                stopMining();
                BlockState state = world.getBlockState(pos);
                float h = state.getHardness(world, pos);
                if (h >= 0 && !state.isAir() && ctx.canBreakBlock(world, pos) &&
                        !MinecraftForge.EVENT_BUS.post(new BlockDestroyEvent(player, pos)) &&
                        ForgeHooks.getHarvestLevel(state) <= HARVEST_LEVEL) {
                    mining = pos.toImmutable();
                    hardness = Math.max(h, 0.01f);
                    hardnessLeft = h;
                }
                return;
            }
            hardnessLeft -= lerp(0.2f, 0.9f);
            if (hardnessLeft <= 0) {
                breakBlock(world, mining);
                ctx.addSkillExp(0.0012f);
                stopMining();
            } else {
                world.setBlockBreakingInfo(player.getId(), mining, (int) ((1 - hardnessLeft / hardness) * 10) - 1);
            }
        }

        private void breakBlock(World world, BlockPos pos) {
            BlockState state = world.getBlockState(pos);
            world.playSound(null, pos, state.getSoundGroup().getBreakSound(), SoundCategory.BLOCKS, 0.7f, 1.0f);
            if (world instanceof ServerWorld sw) {
                for (ItemStack drop : Block.getDroppedStacks(state, sw, pos, world.getBlockEntity(pos), player, ItemStack.EMPTY)) {
                    Block.dropStack(world, pos, drop);
                }
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState());
            Vec3d c = Vec3d.ofCenter(pos), axis = c.subtract(player.getEyePos());
            HydroEffects.burst(player, c, axis.lengthSquared() > 1e-6 ? axis.normalize() : new Vec3d(0, -1, 0), 0.5f, 5, 10, 0.4f);
        }

        private void stopMining() {
            if (mining != null) {
                player.getWorld().setBlockBreakingInfo(player.getId(), mining, -1);
                mining = null;
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void hd_end() {
            if (gen < 0) {
                return;
            }
            stopMining();
            if (serpentsAlive()) {
                HydroData data = data();
                data.setDrill(false);
                data.release(1, gen);
            }
            ctx.setCooldown((int) lerp(20, 8));
        }

    }

}
