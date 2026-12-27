package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.util.MathUtils;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Transmutation (Dark Matter, level 4, passive, wings not needed): mining stone, the player may change some of it into
 * an ore: 4 % to 15 % chance to get one more drop, an ore block (the deepslate version under deepslate).
 */
public class Transmutation extends Skill {

    public static final Transmutation INSTANCE = new Transmutation();

    /** Ores and weights. */
    private static final Block[] ORES = { Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE,
            Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE };
    private static final Block[] DEEP_ORES = { Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE,
            Blocks.DEEPSLATE_COPPER_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
            Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE };
    private static final int[] WEIGHTS = { 34, 25, 15, 8, 8, 5, 3, 2 };

    private Transmutation() {
        super("transmutation", 4);
        canControl = false;
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> onMined(world, player, pos, state));
    }

    private static boolean isStone(BlockState state) {
        return state.isOf(Blocks.STONE) || state.isOf(Blocks.GRANITE) || state.isOf(Blocks.DIORITE) ||
                state.isOf(Blocks.ANDESITE) || state.isOf(Blocks.TUFF) || state.isOf(Blocks.DEEPSLATE);
    }

    private void onMined(World world, PlayerEntity player, BlockPos pos, BlockState state) {
        if (world.isClient || player.isCreative() || !isStone(state)) {
            return;
        }
        AbilityData aData = AbilityData.get(player);
        if (aData.getCategoryNullable() != VanillaCategories.darkMatter || !aData.isSkillLearned(this)) {
            return;
        }
        AbilityContext ctx = AbilityContext.of(player, this);
        ctx.addSkillExp(0.0003f);
        if (world.random.nextFloat() >= MathUtils.lerpf(0.04f, 0.15f, aData.getSkillExp(this))) {
            return;
        }
        int total = 0;
        for (int w : WEIGHTS) {
            total += w;
        }
        int roll = world.random.nextInt(total), i = 0;
        while (roll >= WEIGHTS[i]) {
            roll -= WEIGHTS[i++];
        }
        Block ore = (state.isOf(Blocks.DEEPSLATE) ? DEEP_ORES : ORES)[i];
        Block.dropStack(world, pos, new ItemStack(ore));
        Vec3d at = Vec3d.ofCenter(pos);
        DMEffects.sparkle(player, at, 0.6f);
        world.playSound(null, pos, DMSounds.CHIME, SoundCategory.PLAYERS, 0.8f, 1.6f);
        ctx.addSkillExp(0.003f);
    }

}
