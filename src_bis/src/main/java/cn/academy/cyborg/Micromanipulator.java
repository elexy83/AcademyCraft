package cn.academy.cyborg;

import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;

/**
 * The bare hand of a player with a Micromanipulator (not part of the original mod, see CYBORG.md): it digs like an iron tool;
 * crouching, it takes the blocks out whole. What it adds to the speed of all his tools is in CyborgEffects.
 */
public final class Micromanipulator {

    private Micromanipulator() {}

    /** The speed of an iron tool. */
    private static final float IRON = 6;

    private static boolean bare(PlayerEntity p) {
        return p.getMainHandStack().isEmpty() && CyborgData.works(p, CyborgPart.MICROMANIPULATOR);
    }

    private static boolean toolWork(BlockState s) {
        return s.isIn(BlockTags.PICKAXE_MINEABLE) || s.isIn(BlockTags.AXE_MINEABLE) || s.isIn(BlockTags.SHOVEL_MINEABLE) ||
                s.isIn(BlockTags.HOE_MINEABLE);
    }

    public static float speed(PlayerEntity p, BlockState s, float speed) {
        return speed < IRON && toolWork(s) && bare(p) ? IRON : speed;
    }

    public static boolean digs(PlayerEntity p, BlockState s) {
        return toolWork(s) && !s.isIn(BlockTags.INCORRECT_FOR_IRON_TOOL) && bare(p);
    }

    /** The tool that the drops of a block see. */
    public static ItemStack tool(PlayerEntity p, ItemStack tool) {
        if (!tool.isEmpty() || !p.isSneaking() || !bare(p)) {
            return tool;
        }
        ItemStack fine = new ItemStack(Items.IRON_PICKAXE);
        p.getWorld().getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.SILK_TOUCH)
                .ifPresent(e -> fine.addEnchantment(e, 1));
        return fine;
    }

}
