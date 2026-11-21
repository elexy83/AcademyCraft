package cn.academy.support.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Port of IACRecipeCategory (JEI 4 for 1.12 → JEI 19). The recipe wrappers' ingredients are the recipe objects'
 * input / output stacks; the uid stays the block's 1.12 translation key ("academy:tile.ac_..."). JEI 4 drew a slot's
 * item 1 pixel inside the given slot position: JEI 19 slots are placed at the item's position. The background
 * (getBackground of JEI 4) is drawn by draw(), JEI 19's getBackground being deprecated.
 */
public abstract class IACRecipeCategory<T> implements IRecipeCategory<T>
{
    Block block;
    private final RecipeType<T> recipeType;

    public IACRecipeCategory(Block block, String uid, Class<? extends T> recipeClass)
    {
        this.block = block;
        this.recipeType = RecipeType.create("academy", uid, recipeClass);
    }

    protected abstract List<SlotPos> getInputs();
    protected abstract List<SlotPos> getOutputs();

    /** The input stacks of a recipe, one list per input (IIngredients#getInputs). */
    protected abstract List<List<ItemStack>> getInputStacks(T recipe);

    /** The output stacks of a recipe, one list per output (IIngredients#getOutputs). */
    protected abstract List<List<ItemStack>> getOutputStacks(T recipe);

    /** IRecipeCategory#getBackground of JEI 4. */
    protected abstract IDrawable getCategoryBackground();

    @Override
    public RecipeType<T> getRecipeType()
    {
        return recipeType;
    }

    @Override
    public Text getTitle()
    {
        return block.getName();
    }

    @Override
    public int getWidth()
    {
        return getCategoryBackground().getWidth();
    }

    @Override
    public int getHeight()
    {
        return getCategoryBackground().getHeight();
    }

    @Override
    public void draw(T recipe, IRecipeSlotsView recipeSlotsView, DrawContext guiGraphics, double mouseX, double mouseY)
    {
        getCategoryBackground().draw(guiGraphics);
    }

    /** JEI 4 used the first catalyst. */
    @Override
    @Nullable
    public IDrawable getIcon()
    {
        return null;
    }

    public ItemStack getBlockStack() {
        return new ItemStack(block.asItem(), 1);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses)
    {
        List<SlotPos> inputSlots = this.getInputs();//获取GUI上所有的输入槽
        List<List<ItemStack>> inputStacks = this.getInputStacks(recipe);//(推测是)获取NEI中的输入表（可能是空的）

        for (int idx = 0; idx < inputSlots.size(); ++idx) {
            SlotPos pos = inputSlots.get(idx);
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, pos.x + 1, pos.y + 1);//初始化可用槽位，以便放入所有可用的ItemStack类型？
            if (idx < inputStacks.size()) {
                slot.addItemStacks(inputStacks.get(idx));//？
            }
        }

        List<SlotPos> outputSlots = this.getOutputs();
        List<List<ItemStack>> outputStacks = this.getOutputStacks(recipe);

        for (int i = 0; i < outputSlots.size(); ++i) {
            SlotPos pos = outputSlots.get(i);
            var slot = builder.addSlot(RecipeIngredientRole.OUTPUT, pos.x + 1, pos.y + 1);
            if (i < outputStacks.size()) {
                slot.addItemStacks(outputStacks.get(i));
            }
        }
    }
}
