package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.context.IConsumptionProvider;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

import static cn.lambdalib2.util.RandUtils.RNG;
import static cn.lambdalib2.util.VecUtils.add;
import static cn.lambdalib2.util.VecUtils.entityHeadPos;
import static cn.lambdalib2.util.VecUtils.multiply;
import static cn.lambdalib2.util.VecUtils.setMotion;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * object BlastwaveContext + class BlastwaveContext of DirectedBlastwave.scala.
 * <p>
 * Block#dropBlockAsItemWithChance(chance 1, fortune 0) is Block.dropStacks; new ItemStack(block) is the block's item
 * (empty for the blocks without one, as in 1.12); setBlockToAir sets the air block.
 * <p>
 * Kept from the original: the push given to the hurt entities replaces the knockback motion; at full experience the
 * blocks (air included) are given as their item at their corner; the context isn't terminated by the server after a
 * performed blast (the client ends it after the punch animation).
 */
public class BlastwaveContext extends Context<DirectedBlastwave> implements IConsumptionProvider {

    static final String MSG_EFFECT = "effect";
    static final String MSG_PERFORM = "perform";
    static final String MSG_ATTACK_ENTITY = "entity";
    static final String MSG_GENERATE_EFFECT_BLOCKS = "effect_blocks";

    final int MIN_TICKS = 6;
    final int MAX_ACCEPTED_TICKS = 50;
    final int MAX_TOLERANT_TICKS = 200;
    final int PUNCH_ANIM_TICKS = 6;

    int ticker = 0;

    boolean punched = false;
    int punchTicker = 0;

    private final float consumption = MathUtils.lerpf(160, 200, ctx.getSkillExp());

    private final float breakProb = MathUtils.lerpf(0.5f, 0.8f, ctx.getSkillExp());

    private final float breakHardness;

    private final float damage = MathUtils.lerpf(10, 25, ctx.getSkillExp());

    private final float dropRate = MathUtils.lerpf(0.4f, 0.9f, ctx.getSkillExp());

    private final int cooldown = (int) MathUtils.lerpf(80, 50, ctx.getSkillExp());

    public BlastwaveContext(PlayerEntity p) {
        super(p, DirectedBlastwave.INSTANCE);
        float exp = ctx.getSkillExp();
        if (exp < 0.25f) {
            breakHardness = 2.9f;
        } else if (exp < 0.5f) {
            breakHardness = 25f;
        } else {
            breakHardness = 55f;
        }
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        if (ticker > MIN_TICKS && ticker < MAX_ACCEPTED_TICKS) {
            sendToServer(MSG_PERFORM, ticker);
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    void l_keyAbort() {
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void l_tick() {
        if (isLocal()) {
            ticker += 1;
            if (ticker >= MAX_TOLERANT_TICKS) {
                terminate();
            }
            if (punched) {
                punchTicker += 1;
            }
            if (punched && punchTicker > PUNCH_ANIM_TICKS) {
                terminate();
            }
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform(int ticks) {
        World world = world();
        if (tryConsume()) {
            RayTraceResult trace = Raytrace.traceLiving(player, 4, EntitySelectors.living());
            Vec3d position;
            if (trace == null) {
                position = add(player.getPos(), multiply(player.getRotationVector(), 4));
            } else if (trace.typeOfHit == RayTraceResult.Type.BLOCK) {
                position = new Vec3d(trace.getBlockPos().getX(), trace.getBlockPos().getY(), trace.getBlockPos().getZ());
            } else if (trace.typeOfHit == RayTraceResult.Type.ENTITY) {
                position = entityHeadPos(trace.entityHit);
            } else {
                position = trace.hitVec;
            }

            ctx.setCooldown(cooldown);
            sendToClient(MSG_PERFORM, position);

            boolean effective = false;

            // Hurt entities around
            List<Entity> entities = WorldUtils.getEntities(world,
                position.x, position.y, position.z,
                3, EntitySelectors.exclude(player));

            for (Entity entity : entities) {
                // Port fix: a player whose Vector Reflection is on is not thrown back (it absorbs the blast)
                boolean reflects = VecReflection.reflects(entity);
                ctx.attack(entity, damage);
                if (!reflects) {
                    knockback(entity);

                    Vec3d delta = multiply(subtract(entity.getPos(), player.getPos()).normalize(), 0.24);
                    setMotion(entity, delta);
                }
                effective = true;
            }

            sendToClient(MSG_ATTACK_ENTITY, (Object) entities.toArray(new Entity[0]));

            // Destroy blocks around
            {
                int x = (int) Math.round(position.x), y = (int) Math.round(position.y), z = (int) Math.round(position.z);

                for (int i = x - 3; i < x + 3; ++i) {
                    for (int j = y - 3; j < y + 3; ++j) {
                        for (int k = z - 3; k < z + 3; ++k) {
                            int dx = i - x, dy = j - y, dz = k - z;
                            int distSq = dx * dx + dy * dy + dz * dz;
                            if ((distSq <= 6) && (distSq == 0 || RNG.nextFloat() < breakProb)) {
                                BlockPos bPos = new BlockPos(i, j, k);
                                BlockState state = world.getBlockState(bPos);
                                Block block = state.getBlock();
                                float hardness = state.getHardness(world, bPos);
                                if (0 <= hardness && hardness <= breakHardness && ctx.getSkillExp() == 1f) {
                                    if (ctx.canBreakBlock(player.getWorld(), bPos)) { //Can place
                                        ItemStack itemStack = new ItemStack(block);
                                        world.spawnEntity(new ItemEntity(world, i, j, k, itemStack));
                                        world.setBlockState(bPos, Blocks.AIR.getDefaultState());
                                    }
                                } else if (0 <= hardness && hardness <= breakHardness && ctx.canBreakBlock(world, i, j, k)) {
                                    // This line causes the sound effect unable to be heard.
                                    // So strange...
                                    //> world.playSoundEffect(i + 0.5, j + 0.5, k + 0.5, block.stepSound.getBreakSound, .5f, 1f)

                                    if (ctx.canBreakBlock(player.getWorld(), bPos)) { //Can place
                                        if (RNG.nextFloat() < dropRate && world instanceof ServerWorld sw) {
                                            Block.dropStacks(world.getBlockState(bPos), sw, bPos, world.getBlockEntity(bPos));
                                        }

                                        world.setBlockState(bPos, Blocks.AIR.getDefaultState());
                                    }
                                }
                            }
                        }
                    }
                }
            }

            sendToClient(MSG_GENERATE_EFFECT_BLOCKS, new Vec3d(position.x, position.y, position.z));

            ctx.addSkillExp(effective ? 0.0025f : 0.0012f);

        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_ATTACK_ENTITY, side={Side.CLIENT})
    void c_effect(Entity[] entities) {
        for (Entity e : entities) {
            if (!VecReflection.reflects(e)) {
                knockback(e);
            }
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    void c_perform(Vec3d pos) {
        sendToSelf(MSG_EFFECT, new Vec3d(pos.x, pos.y, pos.z));

        punched = true;
    }

    private boolean tryConsume() {
        float overload = MathUtils.lerpf(50, 30, ctx.getSkillExp());

        return ctx.consume(overload, consumption);
    }

    @Override
    public float getConsumptionHint() {
        return consumption;
    }

    private void knockback(Entity targ) {
        Vec3d delta = subtract(entityHeadPos(player), entityHeadPos(targ));
        delta = delta.normalize();
        delta = new Vec3d(delta.x, delta.y - 0.4f, delta.z);
        delta = delta.normalize();

        targ.setPosition(targ.getX(), targ.getY() + 0.1, targ.getZ());
        setMotion(targ, multiply(delta, -1.2f));
    }

}
