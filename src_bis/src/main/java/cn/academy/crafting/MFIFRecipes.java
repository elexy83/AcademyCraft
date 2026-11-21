package cn.academy.crafting;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import cn.academy.block.tileentity.TileMetalFormer.Mode;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

// TODO: Make recipes data driven
/**
 * 1.21: the ore dictionary (OreDictionary.getOres("oreGold")...) is replaced by the conventional item tags
 * ("c:ores/gold", "c:ingots/copper"...). Tags and smelting recipes are only known once the server has loaded its data:
 * the ore dictionary recipes are (re)built by {@link #initOreDictRecipes} (server start / data pack reload, and on a
 * client connected to a remote server when it receives the tags).
 */
public class MFIFRecipes {

    /* @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        ImagFusorRecipes ifr = ImagFusorRecipes.INSTANCE;
        ifr.addRecipe(new ItemStack(ACItems.crystal_low), 3000, new ItemStack(ACItems.crystal_normal));
        ifr.addRecipe(new ItemStack(ACItems.crystal_normal), 8000, new ItemStack(ACItems.crystal_pure));

        MetalFormerRecipes mfr = MetalFormerRecipes.INSTANCE;
        mfr.add(new ItemStack(ACItems.imag_silicon_ingot), new ItemStack(ACItems.wafer, 2), Mode.INCISE);
        mfr.add(new ItemStack(ACItems.wafer), new ItemStack(ACItems.imag_silicon_piece, 4), Mode.INCISE);
        mfr.add(new ItemStack(ACItems.data_chip), new ItemStack(ACItems.calc_chip), Mode.ETCH);
        mfr.add(new ItemStack(Items.IRON_INGOT), new ItemStack(ACItems.reinforced_iron_plate), Mode.PLATE);
        mfr.add(new ItemStack(ACItems.constraint_ingot), new ItemStack(ACItems.constraint_plate), Mode.PLATE);
        mfr.add(new ItemStack(ACBlocks.item_imagsil_ore), new ItemStack(ACItems.imag_silicon_ingot, 4), Mode.REFINE);
        mfr.add(new ItemStack(ACBlocks.item_constraint_metal), new ItemStack(ACItems.constraint_ingot, 2), Mode.REFINE);
        mfr.add(new ItemStack(ACBlocks.item_reso_ore), new ItemStack(ACItems.reso_crystal, 3), Mode.REFINE);
        mfr.add(new ItemStack(ACBlocks.item_crystal_ore), new ItemStack(ACItems.crystal_low, 4), Mode.REFINE);
        mfr.markFixed();
    }

    /**
     * The ore dictionary part of init.
     * @param recipeManager smelting recipes (for the default refine recipes), may be null
     */
    public static void initOreDictRecipes(RecipeManager recipeManager, World world) {
        List<Object[]> recipes = new ArrayList<>();

        addOreDictRefineRecipe(recipes, "gold", new ItemStack(Items.GOLD_INGOT,2));
        addOreDictRefineRecipe(recipes, "iron", new ItemStack(Items.IRON_INGOT,2));
        addOreDictRefineRecipe(recipes, "emerald", new ItemStack(Items.EMERALD,2));
        addOreDictRefineRecipe(recipes, "quartz", new ItemStack(Items.QUARTZ,2));
        addOreDictRefineRecipe(recipes, "diamond", new ItemStack(Items.DIAMOND,2));
        addOreDictRefineRecipe(recipes, "redstone", new ItemStack(Blocks.REDSTONE_BLOCK));
        addOreDictRefineRecipe(recipes, "lapis", new ItemStack(Items.LAPIS_LAZULI,12)); // Items.DYE, 12, 4
        addOreDictRefineRecipe(recipes, "coal", new ItemStack(Items.COAL,2));
        String[] defaults = { "copper", "tin", "silver", "lead", "aluminum", "nickel", "platinum", "iridium", "mithril" };
        for (String name : defaults) {
            addDefaultOreDictRefineRecipe(recipes, name, recipeManager, world);
        }

        MetalFormerRecipes.INSTANCE.setOreDictRecipes(recipes);
    }

    /** OreDictionary.getOres of 1.12: the items of a conventional tag. */
    private static List<ItemStack> getOres(String tag) {
        List<ItemStack> ret = new ArrayList<>();
        for (RegistryEntry<Item> e : Registries.ITEM.iterateEntries(TagKey.of(RegistryKeys.ITEM, Identifier.of("c", tag)))) {
            ret.add(new ItemStack(e.value()));
        }
        return ret;
    }

    private static void addOreDictRefineRecipe(List<Object[]> recipes, String orename, ItemStack output)
    {
        for (ItemStack ore : getOres("ores/" + orename))
            recipes.add(new Object[] { ore, output, Mode.REFINE });
    }

    private static void addOreDictRefineRecipe(List<Object[]> recipes, String orename, String outputname,
                                               RecipeManager recipeManager, World world)
    {
        List<ItemStack> outputList = getOres(outputname);
        if (outputList == null || outputList.size() == 0)
            return;
        ItemStack output = outputList.get(0).copy();
        List<ItemStack> oreList = getOres(orename);
        if (oreList == null || oreList.size() == 0)
            return;
        if (recipeManager == null)
            return;
        ItemStack stack = recipeManager.getFirstMatch(RecipeType.SMELTING, new SingleStackRecipeInput(oreList.get(0)), world)
                .map(r -> r.value().getResult(world.getRegistryManager()))
                .orElse(ItemStack.EMPTY);
        if (stack.isEmpty())
            return;
        int outputsize = stack.getCount();
        outputsize = outputsize < 32 ? (2 * outputsize) : 64;
        output.setCount(outputsize);
        for(ItemStack ore : oreList)
        {
            recipes.add(new Object[] { ore, output, Mode.REFINE });
        }
    }

    private static void addDefaultOreDictRefineRecipe(List<Object[]> recipes, String orename,
                                                      RecipeManager recipeManager, World world)
    {
        addOreDictRefineRecipe(recipes, "ores/" + orename, "ingots/" + orename, recipeManager, world);
    }
}
