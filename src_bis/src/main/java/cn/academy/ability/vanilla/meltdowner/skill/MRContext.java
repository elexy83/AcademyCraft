package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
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
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import static cn.lambdalib2.util.MathUtils.lerpf;

/**
 * class MRContext of MineRaysBase.scala.
 */
public abstract class MRContext extends Context<MineRaysBase> {

    public static final String MSG_PARTICLES = "particles";

    public MRContext(PlayerEntity p, MineRaysBase _skill) {
        super(p, _skill);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onEnd() {
        terminate();
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        terminate();
    }

    protected int x = -1;
    protected int y = -1;
    protected int z = -1;
    protected float hardnessLeft = Float.MAX_VALUE;
    protected float exp = ctx.getSkillExp();

    private float overloadKeep = 0f;

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_onStart() {
        ctx.consume(lerpf(o_l, o_r, exp), 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        if (!ctx.consume(0, lerpf(cp_l, cp_r, exp)) && !isRemote()) terminate();

        World world = world();
        RayTraceResult result = Raytrace.traceLiving(player, range, EntitySelectors.nothing());
        if (result != null) {
            BlockPos pos = result.getBlockPos();
            if (pos.getX() != x || pos.getY() != y || pos.getZ() != z) {
                BlockState is = world.getBlockState(pos);
                if (!MinecraftForge.EVENT_BUS.post(new BlockDestroyEvent(player, pos)) &&
                    ForgeHooks.getHarvestLevel(is) <= harvestLevel) {
                    x = pos.getX();
                    y = pos.getY();
                    z = pos.getZ();
                    hardnessLeft = is.getHardness(world, pos);
                    if (hardnessLeft < 0) hardnessLeft = Float.MAX_VALUE;
                } else {
                    x = -1;
                    y = -1;
                    z = -1;
                }
            } else {
                hardnessLeft -= lerpf(speed_l, speed_r, exp);
                if (hardnessLeft <= 0) {
                    BlockState is = world.getBlockState(pos);
                    Block block = is.getBlock();
                    onBlockBreak(world, new BlockPos(x, y, z), block);
                    ctx.addSkillExp(expincr);
                    x = -1;
                    y = -1;
                    z = -1;
                }
                sendToClient(MSG_PARTICLES, x, y, z);
            }
        } else {
            x = -1;
            y = -1;
            z = -1;
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER})
    private void s_terminated() {
        ctx.setCooldown((int) lerpf(cd_l, cd_r, exp));
    }

    private float range = .0f;
    private float speed_l = .0f;
    private float speed_r = .0f;
    private float cp_l = .0f;
    private float cp_r = .0f;
    private float o_l = .0f;
    private float o_r = .0f;
    private float cd_l = .0f;
    private float cd_r = .0f;
    private float expincr = .0f;
    private int harvestLevel = 0;

    protected void setRange(float _range) {
        range = _range;
    }

    protected void setHarvestLevel(int _level) {
        harvestLevel = _level;
    }

    protected void setSpeed(float l, float r) {
        speed_l = l;
        speed_r = r;
    }

    protected void setConsumption(float l, float r) {
        cp_l = l;
        cp_r = r;
    }

    protected void setOverload(float l, float r) {
        o_l = l;
        o_r = r;
    }

    protected void setCooldown(float l, float r) {
        cd_l = l;
        cd_r = r;
    }

    protected void setExpIncr(float amt) {
        expincr = amt;
    }

    protected abstract void onBlockBreak(World world, BlockPos pos, Block block);

    /**
     * Block#dropBlockAsItemWithChance(world, pos, state, chance, fortune) of 1.12 (server side, no experience). 1.21's
     * loot reads the fortune level from the tool: a stick with that level of Fortune.
     */
    protected static void dropBlockAsItemWithChance(World world, BlockPos pos, BlockState state, float chance, int fortune) {
        if (!(world instanceof ServerWorld sw)) {
            return;
        }
        ItemStack tool = ItemStack.EMPTY;
        if (fortune > 0) {
            tool = new ItemStack(Items.STICK);
            tool.addEnchantment(sw.getRegistryManager().get(RegistryKeys.ENCHANTMENT)
                .getEntry(Enchantments.FORTUNE).orElseThrow(), fortune);
        }
        for (ItemStack drop : Block.getDroppedStacks(state, sw, pos, world.getBlockEntity(pos), null, tool)) {
            if (world.random.nextFloat() <= chance) {
                Block.dropStack(world, pos, drop);
            }
        }
    }

}
