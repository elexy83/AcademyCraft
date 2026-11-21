package cn.academy.item;

import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import com.google.common.base.Preconditions;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Consumer;

/**
 * 1.21: the category id is the 1.12 metadata ({@link ItemMeta}).
 */
public class ItemInductionFactor extends Item implements ISubItems {

    public static Category getCategory(ItemStack stack) {
        checkStack(stack);
        return CategoryManager.INSTANCE.getCategory(ItemMeta.get(stack));
    }

    public static void setCategory(ItemStack stack, Category cat) {
        checkStack(stack);
        ItemMeta.set(stack, cat.getCategoryID());
    }

    private static void checkStack(ItemStack stack) {
        Preconditions.checkArgument(stack.getItem() instanceof ItemInductionFactor);
    }

    public ItemInductionFactor() {
        // setMaxStackSize(1)
        super(new Item.Settings().maxCount(1));
    }

    public ItemStack create(Category cat) {
        ItemStack stack = new ItemStack(this);
        setCategory(stack, cat);
        return stack;
    }

    /** getSubItems of 1.12 (in the AcademyCraft tab only). */
    @Override
    public void getSubItems(Consumer<ItemStack> items) {
        for (Category c : CategoryManager.INSTANCE.getCategories()) {
            items.accept(create(c));
        }
    }

    /** addInformation of 1.12 */
    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.literal(getCategory(stack).getDisplayName()));
    }

}
