package cn.academy.ability.vanilla.meltdowner.skill;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * class BasicMRContext of MineRayBasic.scala.
 * <p>
 * Kept from the original: World#playSound(x, y, z, ..., distanceDelay) only plays on the client, it does nothing on
 * the server, where blocks are broken.
 */
public class BasicMRContext extends MRContext {

    public BasicMRContext(PlayerEntity p) {
        super(p, MineRayBasic.INSTANCE);
        setRange(10);
        setHarvestLevel(2);
        setSpeed(0.2f, 0.4f);
        setConsumption(12.0f, 7.0f);
        setOverload(200f, 150f);
        setCooldown(40f, 20f);
        setExpIncr(0.0005f);
    }

    @Override
    protected void onBlockBreak(World world, BlockPos pos, Block block) {
        BlockState st = world.getBlockState(pos);
        SoundEvent snd = st.getSoundGroup().getBreakSound();
        world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, snd, SoundCategory.BLOCKS, .5f, 1f, false);
        dropBlockAsItemWithChance(world, pos, world.getBlockState(pos), 1.0f, 0);
        world.setBlockState(pos, Blocks.AIR.getDefaultState());
    }

}
