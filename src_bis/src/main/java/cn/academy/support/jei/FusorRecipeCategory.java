package cn.academy.support.jei;

import cn.academy.ACBlocks;
import cn.academy.crafting.ImagFusorRecipes;
import cn.academy.crafting.ImagFusorRecipes.IFRecipe;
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
public class FusorRecipeCategory extends IACRecipeCategory<IFRecipe>
{
    private static Identifier bg = Identifier.of("academy", "textures/guis/nei_fusor.png");
    private IGuiHelper guiHelper;
    private final IDrawable gui;

    public FusorRecipeCategory(IGuiHelper guiHelper)
    {
        super(ACBlocks.imag_fusor, "tile.ac_imag_fusor", IFRecipe.class);
        this.guiHelper = guiHelper;
        gui = guiHelper.drawableBuilder(bg, 0, 0, 115, 66).setTextureSize(115, 66).build();
    }

    @Override
    public Text getTitle() {
        return Text.translatable("tile.ac_imag_fusor.name");
    }

    //TODO 物品槽的具体位置还需要调整
    @Override
    public List<SlotPos> getInputs() {
        return Collections.singletonList(new SlotPos(5, 36));
    }


    @Override
    public List<SlotPos> getOutputs() {
        return Collections.singletonList(new SlotPos(93, 36));
    }

    static List<IFRecipe> loadCraftingRecipes() {
        return new ArrayList<>(ImagFusorRecipes.INSTANCE.getAllRecipe());
    }

    @Override
    protected List<List<ItemStack>> getInputStacks(IFRecipe r) {
        return Collections.singletonList(Collections.singletonList(r.consumeType));
    }

    @Override
    protected List<List<ItemStack>> getOutputStacks(IFRecipe r) {
        //r.cost
        return Collections.singletonList(Collections.singletonList(r.output));
    }

    @Override
    protected IDrawable getCategoryBackground() {
        /*

        HudUtils.rect(24.5f, 0, 0, 0, 115, 66, 115, 66);
        GL20.glUseProgram(0);
        if(tick >= 50) tick = 0;
        GL11.glEnable(GL11.GL_BLEND);
        Resources.font().draw(String.valueOf(((IFCachedRecipe) arecipes.get(recipe)).liquid),
                75, 11.5f, new FontOption(13, new Color(0xFF373737)));
        ShaderMono.instance().useProgram();
        GL11.glColor4f(55f / 151, 55f / 151, 55f / 151, 1);
        RenderUtils.loadTexture(new ResourceLocation("academy:textures/guis/progress/progress_fusor.png"));
        HudUtils.rect(62, 40.5f, 0, 0, 40d * (tick / 50d), 10, 126 * (tick / 50d), 30);
        GL20.glUseProgram(0);
         */
        return gui;
    }

}
