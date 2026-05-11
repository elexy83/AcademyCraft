package cn.academy.datagen;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.data.server.recipe.RecipeExporter;
import net.minecraft.data.server.recipe.ShapedRecipeJsonBuilder;
import net.minecraft.item.Items;
import net.minecraft.recipe.book.RecipeCategory;
import net.minecraft.registry.RegistryWrapper;

import java.util.concurrent.CompletableFuture;

public class ACRecipeProvider extends FabricRecipeProvider {

    public ACRecipeProvider(FabricDataOutput output, CompletableFuture<RegistryWrapper.WrapperLookup> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    public void generate(RecipeExporter exporter) {
        // Some basic examples
        ShapedRecipeJsonBuilder.create(RecipeCategory.MISC, ACItems.COIN, 8)
                .pattern(" I ")
                .pattern("I I")
                .pattern(" I ")
                .input('I', Items.IRON_NUGGET)
                .criterion(hasItem(Items.IRON_NUGGET), conditionsFromItem(Items.IRON_NUGGET))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.BUILDING_BLOCKS, ACBlocks.MACHINE_FRAME)
                .pattern("IRI")
                .pattern("R R")
                .pattern("IRI")
                .input('I', Items.IRON_INGOT)
                .input('R', ACItems.REINFORCED_IRON_PLATE)
                .criterion(hasItem(Items.IRON_INGOT), conditionsFromItem(Items.IRON_INGOT))
                .offerTo(exporter);

        // Basic machine progression recipes
        ShapedRecipeJsonBuilder.create(RecipeCategory.REDSTONE, ACBlocks.SOLAR_GEN)
                .pattern("GGG")
                .pattern("IFI")
                .pattern("III")
                .input('G', Items.GLASS)
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.REDSTONE, ACBlocks.MATRIX)
                .pattern(" I ")
                .pattern("DFD")
                .pattern(" I ")
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .input('D', Items.DIAMOND)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.REDSTONE, ACBlocks.NODE_BASIC)
                .pattern(" G ")
                .pattern("RFR")
                .pattern(" I ")
                .input('G', Items.GLASS)
                .input('R', Items.REDSTONE)
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.DECORATIONS, ACBlocks.DEV_NORMAL)
                .pattern("III")
                .pattern("RFR")
                .pattern("R R")
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .input('R', Items.REDSTONE)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.DECORATIONS, ACBlocks.METAL_FORMER)
                .pattern("I I")
                .pattern("IFI")
                .pattern(" R ")
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .input('R', Items.REDSTONE)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);

        ShapedRecipeJsonBuilder.create(RecipeCategory.DECORATIONS, ACBlocks.IMAG_FUSOR)
                .pattern("GGG")
                .pattern("IFI")
                .pattern(" R ")
                .input('G', Items.GLASS)
                .input('F', ACBlocks.MACHINE_FRAME)
                .input('I', Items.IRON_INGOT)
                .input('R', Items.REDSTONE)
                .criterion(hasItem(ACBlocks.MACHINE_FRAME), conditionsFromItem(ACBlocks.MACHINE_FRAME))
                .offerTo(exporter);
    }
}
