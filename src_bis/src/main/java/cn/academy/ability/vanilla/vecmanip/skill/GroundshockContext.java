package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.IConsumptionProvider;
import cn.academy.ability.context.IStateProvider;
import cn.academy.util.Plotter;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.VecUtils.copy;
import static cn.lambdalib2.util.VecUtils.multiply;

/**
 * object GroundshockContext + class GroundshockContext of Groundshock.scala.
 * <p>
 * 1.13 flattening: the stone variants (one block in 1.12) all become cobblestone, the grass block becomes dirt, and
 * the cave / void airs count as air. Block#dropBlockAsItemWithChance(chance 1, fortune 0) is Block.dropStacks,
 * setBlockToAir sets the air block.
 * <p>
 * Kept from the original: the side offsets are along the look direction (the rotated copy is discarded); the breaks
 * use the plotter point, not the offset one; the anvil sound is World#playSound for the client, silent on the server.
 */
public class GroundshockContext extends Context<Groundshock> implements IConsumptionProvider, IStateProvider {

    static final String MSG_PERFORM = "perform";

    int localTick = 0;

    private final double initEnergy = lerpf(60, 120, ctx.getSkillExp());

    private final float damage = lerpf(4, 6, ctx.getSkillExp());

    private final float consumption = lerpf(80, 150, ctx.getSkillExp());

    private final float overload = lerpf(15, 10, ctx.getSkillExp());

    private final int maxIter = (int) lerpf(10, 25, ctx.getSkillExp());

    private final int cooldown = (int) lerpf(80, 40, ctx.getSkillExp());

    private final float dropRate = lerpf(0.3f, 1.0f, ctx.getSkillExp());

    // y speed given to mobs.
    private final float ySpeed = RandUtils.rangef(0.6f, 0.9f) * lerpf(0.8f, 1.3f, ctx.getSkillExp());

    private final double groundBreakProb = 0.3;

    /** The energy of the current s_perform (a local var of the original, used by breakWithForce). */
    private double energy;

    public GroundshockContext(PlayerEntity p) {
        super(p, Groundshock.INSTANCE);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void l_tick() {
        localTick += 1;

        float pitchDelta;
        int t = localTick;
        if (t < 4) {
            pitchDelta = t / 4.0f;
        } else if (t <= 20) {
            pitchDelta = 1.0f;
        } else if (t <= 25) {
            pitchDelta = 1.0f - (t - 20) / 5.0f;
        } else {
            pitchDelta = 0.0f;
        }

        player.setPitch(player.getPitch() - pitchDelta * 0.2f);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        if (localTick >= 5) {
            sendToServer(MSG_PERFORM);
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    void l_keyAbort() {
        terminate();
    }

    private record Delta(Vec3d delta, double prob) {}

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform() {
        World world = world();
        if (player.isOnGround() && consume()) {
            Vec3d planeLook = player.getRotationVector().normalize();

            Plotter plotter = new Plotter((int) Math.floor(player.getX()), (int) Math.floor(player.getY()) - 1,
                (int) Math.floor(player.getZ()), planeLook.x, 0, planeLook.z);

            int iter = maxIter;

            energy = initEnergy;
            Set<BlockPos> dejavu_blocks = new HashSet<>();
            Set<Entity> dejavu_ent = new HashSet<>();

            Vec3d rot = copy(planeLook);
            rot.rotateY(90); // Kept from the original: the result is discarded

            List<Delta> deltas = List.of(new Delta(new Vec3d(0.0, 0.0, 0.0), 1.0),
                new Delta(rot, 0.7), new Delta(multiply(rot, -1), 0.7), new Delta(multiply(rot, 2), 0.3),
                new Delta(multiply(rot, -2), 0.3));

            Predicate<Entity> selector = EntitySelectors.living().and(EntitySelectors.exclude(player));

            while (energy > 0 && iter > 0) {
                int[] next = plotter.next();
                int x = next[0], y = next[1], z = next[2];

                iter -= 1;

                for (Delta d : deltas) {
                    Vec3d delta = d.delta();
                    double prob = d.prob();

                    BlockPos pos = new BlockPos((int) Math.floor(x + delta.x), (int) Math.floor(y + delta.y),
                        (int) Math.floor(z + delta.z));
                    BlockState is = world.getBlockState(pos);
                    Block block = is.getBlock();

                    if (RandUtils.nextDouble() < prob) {
                        if (!is.isAir() &&
                            !dejavu_blocks.contains(pos)) {
                            dejavu_blocks.add(pos);

                            if (isStone(block)) {
                                world.setBlockState(pos, Blocks.COBBLESTONE.getDefaultState());
                                energy -= 0.4;
                            } else if (block == Blocks.GRASS_BLOCK) {
                                world.setBlockState(pos, Blocks.DIRT.getDefaultState());
                                energy -= 0.2;
                            } else if (block == Blocks.FARMLAND) {
                                energy -= 0.1;
                            } else {
                                energy -= 0.5;
                            }

                            if (RandUtils.nextDouble() < groundBreakProb) {
                                breakWithForce(x, y, z, false);
                            }

                            Box aabb = new Box(pos.getX() - 0.2, pos.getY() - 0.2, pos.getZ() - 0.2,
                                pos.getX() + 1.4, pos.getY() + 2.2, pos.getZ() + 1.4);
                            List<Entity> entities = WorldUtils.getEntities(world, aabb, selector);
                            for (Entity entity : entities) {
                                if (!dejavu_ent.contains(entity)) {
                                    dejavu_ent.add(entity);
                                    energy -= 1;
                                    ctx.attack(entity, damage);

                                    Vec3d motion = entity.getVelocity();
                                    entity.setVelocity(motion.x, ySpeed, motion.z);
                                    ctx.addSkillExp(0.002f);
                                }
                            }
                        }
                    }

                    for (int dy = 1; dy <= 3; ++dy) {
                        breakWithForce(x, y + dy, z, false);
                    }
                }
            }

            energy = Double.MAX_VALUE;
            if (ctx.getSkillExp() == 1) {
                int x0 = (int) player.getX(), y0 = (int) player.getY(), z0 = (int) player.getZ();
                for (int x = x0 - 5; x < x0 + 5; ++x) {
                    for (int y = y0 - 1; y < y0 + 1; ++y) {
                        for (int z = z0 - 5; z < z0 + 5; ++z) {
                            BlockPos pos = new BlockPos(x, y, z);
                            BlockState is = world.getBlockState(pos);
                            float hardness = is.getHardness(world, pos);
                            if (hardness <= 0.6) {
                                breakWithForce(x, y, z, true);
                            }
                        }
                    }
                }
            }

            ctx.addSkillExp(0.001f);
            ctx.setCooldown(cooldown);
            int[][] affected = new int[dejavu_blocks.size()][];
            int i = 0;
            for (BlockPos v : dejavu_blocks) {
                affected[i++] = new int[] { v.getX(), v.getY(), v.getZ() };
            }
            sendToClient(MSG_PERFORM, (Object) affected);
        }
        terminate();
    }

    /** Blocks.STONE of 1.12 (all its variants). */
    private static boolean isStone(Block block) {
        return block == Blocks.STONE || block == Blocks.GRANITE || block == Blocks.POLISHED_GRANITE ||
            block == Blocks.DIORITE || block == Blocks.POLISHED_DIORITE || block == Blocks.ANDESITE ||
            block == Blocks.POLISHED_ANDESITE;
    }

    private void breakWithForce(int x, int y, int z, boolean drop) {
        World world = world();
        BlockPos blockPos = new BlockPos(x, y, z);
        BlockState state = world.getBlockState(blockPos);
        Block block = state.getBlock();

        if (ctx.canBreakBlock(world, x, y, z)) {
            float hardnessEnergy = state.getHardness(world, blockPos);
            if (hardnessEnergy >= 0) {
                if (energy >= hardnessEnergy && block != Blocks.FARMLAND && !state.isLiquid()) {
                    energy -= hardnessEnergy;

                    if (drop && RandUtils.nextFloat() < dropRate && world instanceof ServerWorld sw) {
                        Block.dropStacks(state, sw, blockPos, world.getBlockEntity(blockPos));
                    }

                    world.setBlockState(blockPos, Blocks.AIR.getDefaultState());
                    world.playSound(x + 0.5, y + 0.5, z + 0.5, SoundEvents.BLOCK_ANVIL_DESTROY, SoundCategory.AMBIENT, .5f, 1f, false);
                    //TODO This method seems to be empty.
                }
            }
        }
    }

    @Override
    public float getConsumptionHint() {
        return consumption;
    }

    @Override
    public DelegateState getState() {
        return localTick < 5 ? DelegateState.CHARGE : DelegateState.ACTIVE;
    }

    boolean consume() {
        return ctx.consume(overload, consumption);
    }

}
