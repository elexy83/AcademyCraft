package cn.academy.support.jei;

import cn.academy.ACBlocks;
import cn.academy.crafting.MetalFormerRecipes;
import cn.academy.crafting.MetalFormerRecipes.RecipeObject;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 *
 * @author KSkun
 *
 */
public class MetalFormerRecipeCategory extends IACRecipeCategory<RecipeObject>
{
    private static Identifier bg = Identifier.of("academy", "textures/guis/nei_metalformer.png");
    private IGuiHelper guiHelper;
    private final IDrawable gui;

    public MetalFormerRecipeCategory(IGuiHelper guiHelper)
    {
        super(ACBlocks.metal_former, "tile.ac_metal_former", RecipeObject.class);
        this.guiHelper = guiHelper;
        gui = guiHelper.drawableBuilder(bg, 0, 0, 94, 57).setTextureSize(94, 57).build();
    }


    //TODO 物品槽的具体位置还需要调整
    @Override
    public List<SlotPos> getInputs() {
        return Collections.singletonList(new SlotPos(5, 23));
    }


    @Override
    public List<SlotPos> getOutputs() {
        return Collections.singletonList(new SlotPos(71, 23));
    }

    @Override
    public Text getTitle() {
        return Text.translatable("tile.ac_metal_former.name");
    }

    static List<RecipeObject> loadCraftingRecipes() {
        return new ArrayList<>(MetalFormerRecipes.INSTANCE.getAllRecipes());
    }

    @Override
    protected List<List<ItemStack>> getInputStacks(RecipeObject r) {
        return Collections.singletonList(Collections.singletonList(r.input));
    }

    @Override
    protected List<List<ItemStack>> getOutputStacks(RecipeObject r) {
        //r.mode
        return Collections.singletonList(Collections.singletonList(r.output));
    }

    @Override
    protected IDrawable getCategoryBackground() {
        /*
        HudUtils.rect(35, 0, 0, 0, 94, 57, 94, 57);
        GL20.glUseProgram(0);
        if(tick >= 50) tick = 0;
        ShaderMono.instance().useProgram();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(55f / 151, 55f / 151, 55f / 151, 1);
        RenderUtils.loadTexture(((MFCachedRecipe) arecipes.get(recipe)).mode.texture);
        HudUtils.rect(73, 23, 0, 0, 18, 18, 48, 48);
        RenderUtils.loadTexture(new ResourceLocation("academy:textures/guis/progress/progress_metalformer.png"));
        HudUtils.rect(57, 41, 0, 0, 50d * (tick / 50d), 13, 114d * (tick / 50d), 30);
        GL20.glUseProgram(0);
         */
        return gui;
    }


}
