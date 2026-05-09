package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

/**
 * Mine Ray Expert — Meltdowner level 4. Faster destruction, range 20, harvest lv5.
 * Port of MineRayExpert.scala (Forge 1.12.2).
 */
public class MineRayExpert extends MineRaysBase {

    public static final MineRayExpert INSTANCE = new MineRayExpert();

    private MineRayExpert() { super("mine_ray_expert", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ExpertMRContext(p, this));
    }

    public static class ExpertMRContext extends MRContext {

        public ExpertMRContext(PlayerEntity p, MineRayExpert s) {
            super(p, s);
            range        = 20;
            harvestLevel = 5;
            speed_l      = 0.5f;
            speed_r      = 1.0f;
            cp_l         = 25f;
            cp_r         = 15f;
            o_l          = 300f;
            o_r          = 200f;
            cd_l         = 60f;
            cd_r         = 30f;
            expIncr      = 0.0003f;
        }

        @Override
        protected void onBlockBreak(ServerWorld world, BlockPos pos, BlockState state) {
            var soundGroup = state.getSoundGroup();
            world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    soundGroup.getBreakSound(), SoundCategory.BLOCKS,
                    (soundGroup.getVolume() + 1.0f) / 2.0f, soundGroup.getPitch(), 0L);
            Block.dropStacks(state, world, pos, null, player, ItemStack.EMPTY);
            world.removeBlock(pos, false);
        }
    }
}
