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
 * class ExpertMRContext of MineRayExpert.scala.
 * <p>
 * Kept from the original: World#playSound(x, y, z, ..., distanceDelay) only plays on the client, it does nothing on
 * the server, where blocks are broken.
 */
public class ExpertMRContext extends MRContext {

    public ExpertMRContext(PlayerEntity p) {
        super(p, MineRayExpert.INSTANCE);
        setRange(20);
        setHarvestLevel(5);
        setSpeed(0.5f, 1f);
        setConsumption(25f, 15f);
        setOverload(300f, 200f);
        setCooldown(60f, 30f);
        setExpIncr(0.0003f);
    }

    @Override
    protected void onBlockBreak(World world, BlockPos pos, Block block) {
        BlockState st = world.getBlockState(pos);
        SoundEvent snd = st.getSoundGroup().getBreakSound();
        world.playSound(x + 0.5, y + 0.5, z + 0.5, snd, SoundCategory.BLOCKS, .5f, 1f, false);
        dropBlockAsItemWithChance(world, pos, world.getBlockState(pos), 1.0f, 0);
        world.setBlockState(pos, Blocks.AIR.getDefaultState());
    }

}
