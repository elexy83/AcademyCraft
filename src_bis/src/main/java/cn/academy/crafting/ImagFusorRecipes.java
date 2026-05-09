package cn.academy.crafting;

import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Recipe registry for the Imaginary Fusor machine. */
public class ImagFusorRecipes {

    public static final ImagFusorRecipes INSTANCE = new ImagFusorRecipes();

    public static class IFRecipe {
        public final ItemStack consumeType;
        public final int       consumeLiquid;
        public final ItemStack output;

        public IFRecipe(ItemStack consumeType, int consumeLiquid, ItemStack output) {
            this.consumeType   = consumeType;
            this.consumeLiquid = consumeLiquid;
            this.output        = output;
        }

        public boolean matches(ItemStack input) {
            return !input.isEmpty() && consumeType.getItem() == input.getItem();
        }
    }

    private final List<IFRecipe> recipes = new ArrayList<>();

    private ImagFusorRecipes() {}

    public void addRecipe(ItemStack consume, int liquid, ItemStack output) {
        for (IFRecipe r : recipes)
            if (r.matches(consume))
                throw new IllegalArgumentException("Duplicate ImagFusor recipe for " + consume.getItem());
        recipes.add(new IFRecipe(consume, liquid, output));
    }

    public IFRecipe getRecipe(ItemStack input) {
        for (IFRecipe r : recipes)
            if (r.matches(input)) return r;
        return null;
    }

    public List<IFRecipe> getAllRecipes() { return recipes; }
}
