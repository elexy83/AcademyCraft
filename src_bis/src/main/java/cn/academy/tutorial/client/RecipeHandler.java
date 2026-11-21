package cn.academy.tutorial.client;


import cn.academy.Resources;
import cn.academy.crafting.ImagFusorRecipes;
import cn.academy.crafting.ImagFusorRecipes.IFRecipe;
import cn.academy.crafting.MetalFormerRecipes;
import cn.academy.client.gui.EnergyUIHelper;
import cn.academy.item.ItemMatrixCore;
import cn.academy.item.ItemMatterUnit;
import cn.academy.item.ItemMeta;
import cn.academy.item.MediaItem;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.WidgetContainer;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.render.mc.VanillaRenderCompat;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.render.font.IFont.FontAlign;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.I18n;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.ShapelessRecipe;
import net.minecraft.recipe.SmeltingRecipe;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * 1.21: the crafting and smelting recipes are data of the world the client is in (its recipe manager): they are looked
 * up when the views are built (the original built them at postInit from CraftingManager and FurnaceRecipes). 1.21's
 * recipes only hold Ingredients (the ore dictionary recipes of 1.12 also held items, blocks and lists of stacks).
 */
// TODO Add ImagFusor and MetalFormer handlers
public enum RecipeHandler {
    instance;

    private WidgetContainer windows;
    private Identifier tex = Resources.getTexture("guis/tutorial/crafting_grid");

    /* @StateEventCallback (1.21: called on first use, once the resources are loaded) */
    private static void __init() {
        instance.windows = CGUIDocument.read(Identifier.of("academy:guis/tutorial_windows.xml"));
    }

    private WidgetContainer windows() {
        if (windows == null) {
            __init();
        }
        return windows;
    }

    /**
     * This class displays a 3x3 crafting grid of a recipe.
     */
    static class CraftingGridDisplay extends Widget {

        static final FontOption option = new FontOption(24, FontAlign.CENTER, Colors.white());

        static final int STEP = 43;

        private final StackDisplay[] stacks;
        private final StackDisplay output;
        private final String description;

        CraftingGridDisplay(StackDisplay _output, StackDisplay[] _stacks, String desc) {
            stacks = _stacks;
            output = _output;
            description = desc;

            size(196, 128).centered().scale(0.6f);

            for(int i = 0; i < stacks.length; ++i) {
                int col = i % 3, row = i / 3;

                StackDisplay original = stacks[i];
                if(original != null) {
                    original.disposed = false;
                    original.dirty = true;

                    original.pos(5 + col * STEP, 5 + row * STEP);
                    addWidget(original);
                }
            }

            output.pos(148 + 5, 44 + 5);
            addWidget(output);

            listen(FrameEvent.class, (w, e) ->
            {
                // Renders recipe type hint
                String str = I18n.format("ac.gui.crafttype." + description);
                Resources.font().draw(str, transform.width / 2 - 30, -28, option);
            });
            addComponent(new DrawTexture().setTex(instance.tex));
        }

    }

    /**
     * This class displays one stack slot, possibly multiple stacks alternating.
     */
        static class StackDisplay extends Widget {

        static final double ALTERNATE_TIME = 2;

        private final ItemStack[] stacks;
        double lastAlternate;

        private int current = 0;

        /** 1.21: stacks that had the wildcard metadata (32767) in 1.12, see {@link #drawSmeltRecipe} */
        private boolean wildcard = false;

        public StackDisplay(ItemStack... _stacks) {
            stacks = _stacks;
            transform.setPos(0, 0).setSize(32, 34);
            lastAlternate = GameTimer.getAbsTime() + RandUtils.ranged(-1, 1);

            if(stacks.length != 0) { // Don't draw anything for empty stack
                listen(FrameEvent.class, (w, e) ->
                {
                    double time = GameTimer.getAbsTime();
                    double dt = time - lastAlternate;
                    if(dt > ALTERNATE_TIME) {
                        current = (current + 1) % stacks.length;
                        lastAlternate = time;
                    }

                    ItemStack stack = stacks[current];

                    // Hover effect
                    if(e.hovering) {
                        glColor4d(1, 1, 1, 0.15);
                        HudUtils.colorRect(0, 0, transform.width, transform.height);
                    }

                    // Renders the stack

                    glPushMatrix();
                    glScaled(2, 2, 1);
                    glTranslatef(0, 0, 1.0F);

                    glDisable(GL_LIGHTING);
                    VanillaRenderCompat.enableStandardItemLighting();
                    if (wildcard) {
                        // 1.12's ItemModelMesher had no model for the metadata 32767: the missing model
                        VanillaRenderCompat.renderItemIntoGUI(stack, 0, 0,
                                MinecraftClient.getInstance().getBakedModelManager().getMissingModel());
                    } else {
                        VanillaRenderCompat.renderItemIntoGUI(stack, 0, 0);
                    }
                    VanillaRenderCompat.disableStandardItemLighting();

                    // WTF, you have opened up lighting???
                    glDisable(GL_LIGHTING);
                    glEnable(GL_BLEND);

                    glPopMatrix();

                    glPushMatrix();
                    glTranslated(0, 0, 20);
                    if (e.hovering) {
                        EnergyUIHelper.drawTextBox(stack.getName().getString(),
                                e.mx + 10, e.my - 17, 1000,
                                new FontOption(10 / w.scale, FontAlign.LEFT), true);
                    }
                    glPopMatrix();
                });
            }
        }

        StackDisplay wildcard() {
            wildcard = true;
            return this;
        }

    }

    private ItemStack[] mapToStacks(Ingredient ingredient) {
        return ingredient.getMatchingStacks();
    }

    private StackDisplay[] remap(StackDisplay[] original, int width) {
        StackDisplay[] ret = new StackDisplay[9];
        for(int i = 0; i < original.length; ++i) {
            int row = i / width, col = i % width;
            ret[col + row * 3] = original[i];
        }
        return ret;
    }

    private StackDisplay[] toDisplay(List<Ingredient> ingredients) {
        return ingredients.stream().map(x -> new StackDisplay(mapToStacks(x))).toArray(StackDisplay[]::new);
    }

    private StackDisplay[] toDisplay(ShapedRecipe recipe) {
        return remap(toDisplay(recipe.getIngredients()), recipe.getWidth());
    }

    private StackDisplay[] toDisplay(ShapelessRecipe recipe) {
        return toDisplay(recipe.getIngredients());
    }

    private boolean matchStack(ItemStack s1, ItemStack s2) {
        if(s1 == null || s2 == null) {
            return false;
        }
        if (s1 == ItemStack.EMPTY || s2 == ItemStack.EMPTY)
            return false;
        return s1.getItem() == s2.getItem() &&
                (!hasSubtypes(s1.getItem()) || ItemMeta.get(s1) == ItemMeta.get(s2));
    }

    /** Item#getHasSubtypes of 1.12: the items of the mod that set it (their metadata is {@link ItemMeta}). */
    private static boolean hasSubtypes(Item item) {
        return item instanceof ItemMatrixCore || item instanceof ItemMatterUnit || item instanceof MediaItem;
    }

    private Widget drawMFRecipe(MetalFormerRecipes.RecipeObject recipe) {
        // CGUI Rocks
        Widget ret = windows().getWidget("MetalFormer").copy();
        ret.getWidget("slot_in").addWidget(new StackDisplay(recipe.input).centered());
        ret.getWidget("slot_out").addWidget(new StackDisplay(recipe.output).centered());
        DrawTexture.get(ret.getWidget("mode")).setTex(recipe.mode.texture);
        return ret;
    }

    private Widget drawIFRecipe(IFRecipe recipe) {
        Widget ret = windows().getWidget("ImagFusor").copy();
        ret.getWidget("slot_in").addWidget(new StackDisplay(recipe.consumeType).centered());
        ret.getWidget("slot_out").addWidget(new StackDisplay(recipe.output).centered());
        TextBox.get(ret.getWidget("amount")).setContent(String.valueOf(recipe.consumeLiquid));

        return ret;
    }

    /**
     * @param recipe 1.12: an entry of FurnaceRecipes' smelting list, whose input stack is drawn. The recipes of the
     *  mod (LambdaLib2's recipe script: GameRegistry#addSmelting with a block or an item) had inputs with the wildcard
     *  metadata 32767, which 1.12 drew with the missing model (kept for the recipes of the mod).
     */
    private Widget drawSmeltRecipe(RecipeEntry<SmeltingRecipe> recipe, ItemStack out) {
        Widget ret = windows().getWidget("Smelting").copy();

        StackDisplay in = new StackDisplay(mapToStacks(recipe.value().getIngredients().get(0)));
        if (recipe.id().getNamespace().equals("academy")) {
            in.wildcard();
        }
        ret.getWidget("slot_in").addWidget(in.centered());
        ret.getWidget("slot_out").addWidget(new StackDisplay(out).centered());

        return ret;
    }

    public Widget[] recipeOfBlock(Block block) {
        return recipeOfItem(block.asItem());
    }

    public Widget[] recipeOfItem(Item item) {
        List<ItemStack> lst = new ArrayList<>();
        if (hasSubtypes(item)) {
            lst.addAll(IntStream.range(0, new ItemStack(item).getMaxDamage())
                    .mapToObj(i -> ItemMeta.stack(item, 1, i))
                    .collect(Collectors.toList()));
        } else {
            lst.add(new ItemStack(item));
        }

        return lst.stream().flatMap(stk -> Arrays.stream(recipeOfStack(stk))).toArray(Widget[]::new);
    }

    public Widget[] recipeOfStack(ItemStack stack) {
        List<Widget> ret = new ArrayList<>();

        MinecraftClient mc = MinecraftClient.getInstance();
        RecipeManager recipeManager = mc.world.getRecipeManager();
        RegistryWrapper.WrapperLookup registries = mc.world.getRegistryManager();

        for(RecipeEntry<CraftingRecipe> entry : sortedById(recipeManager.listAllOfType(RecipeType.CRAFTING))) {
            CraftingRecipe o = entry.value();
            ItemStack output = o.getResult(registries);
            if(matchStack(output, stack)) {
                StackDisplay[] arr;
                String desc;

                if(o instanceof ShapedRecipe) {
                    arr = toDisplay((ShapedRecipe) o);
                    desc = "shaped";
                } else if(o instanceof ShapelessRecipe) {
                    arr = toDisplay((ShapelessRecipe) o);
                    desc = "shapeless";
                } else {
                    throw new RuntimeException("Invalid recipe " + o);
                }

                ret.add(new CraftingGridDisplay(new StackDisplay(output), arr, desc));
            }
        }
        { // IF Recipes
            List<Widget> recipes = ImagFusorRecipes.INSTANCE.getAllRecipe().stream()
                    .filter(recipe -> itemDamageEqual(recipe.output, stack))
                    .map(instance::drawIFRecipe)
                    .collect(Collectors.toList());
            ret.addAll(recipes);
        }
        { // MF Recipes
            List<Widget> recipes = MetalFormerRecipes.INSTANCE.getAllRecipes().stream()
                    .filter(recipe -> itemDamageEqual(recipe.output, stack))
                    .map(instance::drawMFRecipe)
                    .collect(Collectors.toList());
            ret.addAll(recipes);
        }
        { // Smelting
            sortedById(recipeManager.listAllOfType(RecipeType.SMELTING))
                    .stream()
                    .filter(entry -> {
                        ItemStack stack2 = entry.value().getResult(registries);
                        return stack2.getItem() == stack.getItem() &&
                                ItemMeta.get(stack2) == ItemMeta.get(stack);
                    })
                    .forEach(entry -> ret.add(drawSmeltRecipe(entry, stack)));
        }

        return ret.toArray(new Widget[ret.size()]);
    }

    /**
     * 1.21 keeps the recipes in hash maps: sorted by id, which keeps the original's order (its recipe script) between
     * the recipes of a same output, named name, name_2, name_3...
     */
    private static <T extends Recipe<?>> List<RecipeEntry<T>> sortedById(Collection<RecipeEntry<T>> recipes) {
        List<RecipeEntry<T>> ret = new ArrayList<>(recipes);
        ret.sort(Comparator.comparing(entry -> entry.id().toString()));
        return ret;
    }

    private boolean itemDamageEqual(ItemStack s1, ItemStack s2) {
        if (s1 == null || s2 == null) { return false; }

        return s1.getItem() == s2.getItem() && ItemMeta.get(s1) == ItemMeta.get(s2);
    }

}
