package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

/**
 * Mine Ray Luck — Meltdowner level 5. Like Expert but drops with Fortune 3.
 * Port of MineRayLuck.scala (Forge 1.12.2).
 */
public class MineRayLuck extends MineRaysBase {

    public static final MineRayLuck INSTANCE = new MineRayLuck();

    private MineRayLuck() { super("mine_ray_luck", 5); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new LuckMRContext(p, this));
    }

    public static class LuckMRContext extends MRContext {

        public LuckMRContext(PlayerEntity p, MineRayLuck s) {
            super(p, s);
            range        = 20;
            harvestLevel = 5;
            speed_l      = 0.5f;
            speed_r      = 1.0f;
            cp_l         = 50f;
            cp_r         = 35f;
            o_l          = 350f;
            o_r          = 300f;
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
            // Apply Fortune 3 to drops
            ItemStack tool = Items.DIAMOND_PICKAXE.getDefaultStack();
            world.getRegistryManager()
                    .get(RegistryKeys.ENCHANTMENT)
                    .getEntry(Enchantments.FORTUNE)
                    .ifPresent(e -> tool.addEnchantment(e, 3));
            Block.dropStacks(state, world, pos, null, player, tool);
            world.removeBlock(pos, false);
        }
    }
}
