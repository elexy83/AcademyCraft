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
 * Mine Ray Basic — Meltdowner level 3. Sustained beam that destroys blocks (harvest lv2, range 10).
 * Port of MineRayBasic.scala (Forge 1.12.2).
 */
public class MineRayBasic extends MineRaysBase {

    public static final MineRayBasic INSTANCE = new MineRayBasic();

    private MineRayBasic() { super("mine_ray_basic", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new BasicMRContext(p, this));
    }

    public static class BasicMRContext extends MRContext {

        public BasicMRContext(PlayerEntity p, MineRayBasic s) {
            super(p, s);
            range        = 10;
            harvestLevel = 2;
            speed_l      = 0.2f;
            speed_r      = 0.4f;
            cp_l         = 12.0f;
            cp_r         = 7.0f;
            o_l          = 200f;
            o_r          = 150f;
            cd_l         = 40f;
            cd_r         = 20f;
            expIncr      = 0.0005f;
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
