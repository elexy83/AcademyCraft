package cn.academy.support.jei;

import cn.academy.AcademyCraft;
import cn.academy.assembly.AssemblyContent;
import cn.academy.assembly.AssemblyRecipe;
import cn.academy.assembly.AssemblyRecipe.Part;
import cn.academy.assembly.ItemPlan;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What the Precision Assembly Unit makes (not part of the original mod, see ASSEMBLY_UNIT.md): its ingredients, its plan and who
 * carries it, its energy, its time. The card is drawn by tools/assembly/gui.py.
 */
public class AssemblyRecipeCategory extends IACRecipeCategory<AssemblyRecipe> {

    private static final int W = 140, H = 63;
    private static final SlotPos PLAN = new SlotPos(88, 4), OUTPUT = new SlotPos(117, 25);

    private final IDrawable gui;

    public AssemblyRecipeCategory(IGuiHelper guiHelper) {
        super(AssemblyContent.UNIT, "tile.ac_assembly_unit", AssemblyRecipe.class);
        gui = guiHelper.drawableBuilder(AcademyCraft.id("textures/guis/nei_assembly.png"), 0, 0, W, H).setTextureSize(W, H).build();
    }

    static List<AssemblyRecipe> loadCraftingRecipes() {
        World world = MinecraftClient.getInstance().world;
        return world == null ? List.of() : AssemblyRecipe.all(world);
    }

    @Override
    public Text getTitle() {
        return Text.translatable("tile.ac_assembly_unit.name");
    }

    @Override
    protected List<SlotPos> getInputs() {
        List<SlotPos> l = new ArrayList<>();
        for (int i = 0; i < 8; ++i) {
            l.add(new SlotPos(5 + i % 4 * 18, 12 + i / 4 * 18));
        }
        return l;
    }

    @Override
    protected List<SlotPos> getOutputs() {
        return List.of(OUTPUT);
    }

    @Override
    protected List<List<ItemStack>> getInputStacks(AssemblyRecipe r) {
        List<List<ItemStack>> l = new ArrayList<>();
        for (Part p : r.parts()) {
            l.add(Arrays.stream(p.ingredient().getMatchingStacks()).map(s -> s.copyWithCount(p.count())).toList());
        }
        return l;
    }

    @Override
    protected List<List<ItemStack>> getOutputStacks(AssemblyRecipe r) {
        return List.of(List.of(r.result()));
    }

    @Override
    protected IDrawable getCategoryBackground() {
        return gui;
    }

    /** The plan isn't used up: whoever makes it has learned it. */
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AssemblyRecipe recipe, IFocusGroup focuses) {
        super.setRecipe(builder, recipe, focuses);
        if (recipe.needsPlan()) {
            builder.addSlot(RecipeIngredientRole.CATALYST, PLAN.x + 1, PLAN.y + 1).addItemStack(ItemPlan.of(recipe.object()))
                    .addRichTooltipCallback((slot, tooltip) -> {
                        tooltip.add(Text.translatable("ac.gui.assembly_unit.carried").formatted(Formatting.GRAY));
                        for (Identifier id : recipe.holders()) {
                            tooltip.add(Text.literal("- ").append(Registries.ENTITY_TYPE.get(id).getName()));
                        }
                    });
        }
    }

    @Override
    public void draw(AssemblyRecipe recipe, IRecipeSlotsView slots, DrawContext ctx, double mouseX, double mouseY) {
        super.draw(recipe, slots, ctx, mouseX, mouseY);
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        String s = String.format("%,d IF", recipe.energy()).replace(',', ' ') + "  -  " + MathHelper.ceil(recipe.time() / 20f) + " s";
        ctx.drawText(font, s, (W - font.getWidth(s)) / 2, H - 11, 0xFF373737, false);
        if (!recipe.needsPlan()) {   // no plan: a line in its place
            ctx.fill(PLAN.x + 6, PLAN.y + 8, PLAN.x + 12, PLAN.y + 9, 0xFF373737);
        }
    }

}
