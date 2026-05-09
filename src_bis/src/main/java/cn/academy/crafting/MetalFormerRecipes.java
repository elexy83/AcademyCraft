package cn.academy.crafting;

import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Recipe registry for the Metal Former machine. */
public class MetalFormerRecipes {

    public static final MetalFormerRecipes INSTANCE = new MetalFormerRecipes();

    public enum Mode { PLATE, INCISE, ETCH, REFINE }

    public static class RecipeObject {
        public final Mode     mode;
        public final ItemStack input;
        public final ItemStack output;

        RecipeObject(ItemStack input, ItemStack output, Mode mode) {
            this.input  = input;
            this.output = output;
            this.mode   = mode;
        }

        public boolean accepts(ItemStack stack, Mode m) {
            return !stack.isEmpty()
                    && mode == m
                    && input.getItem() == stack.getItem()
                    && input.getCount() <= stack.getCount();
        }
    }

    private final List<RecipeObject> recipes = new ArrayList<>();

    private MetalFormerRecipes() {}

    public void add(ItemStack in, ItemStack out, Mode mode) {
        recipes.add(new RecipeObject(in, out, mode));
    }

    public RecipeObject getRecipe(ItemStack input, Mode mode) {
        for (RecipeObject r : recipes)
            if (r.accepts(input, mode)) return r;
        return null;
    }

    public List<RecipeObject> getAllRecipes() { return recipes; }
}
