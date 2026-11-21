package cn.academy.support.jei;

import cn.academy.ACItems;
import cn.academy.item.ItemMeta;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Port of the JEI plugin (@JEIPlugin of JEI 4; JEI for Fabric finds it through the "jei_mod_plugin" entrypoint of
 * fabric.mod.json). JEI 19 registers the recipes and the catalysts in separate steps (IModPlugin#register of JEI 4
 * did both, see addMachineRecipes).
 */
public class SubModule implements IModPlugin {
    public FusorRecipeCategory fusorRecipeCategory;
    public MetalFormerRecipeCategory mfRecipeCategory;

    public SubModule() {
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.of("academy", "jei_plugin");
    }

    /**
     * JEI 4 told the metadata variants apart by itself: always in the ingredient list (UidMode.FULL), and for the
     * recipes only when the item had sub-types (hasSubtypes: matrix core, matter unit, media; not the induction
     * factor). 1.12's metadata is the academy:meta component (ItemMeta), which JEI 19 doesn't know. The variants that
     * only differ by their NBT (energy) were merged by JEI 4 too.
     */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registry) {
        registry.registerSubtypeInterpreter(ACItems.mat_core, new MetaSubtypes(true));
        registry.registerSubtypeInterpreter(ACItems.matter_unit, new MetaSubtypes(true));
        registry.registerSubtypeInterpreter(ACItems.media_item, new MetaSubtypes(true));
        registry.registerSubtypeInterpreter(ACItems.induction_factor, new MetaSubtypes(false));
    }

    private record MetaSubtypes(boolean hasSubtypes) implements ISubtypeInterpreter<ItemStack> {
        @Override
        @Nullable
        public Object getSubtypeData(ItemStack stack, UidContext context) {
            if (!hasSubtypes && context == UidContext.Recipe) {
                return null;
            }
            return ItemMeta.get(stack);
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            Object data = getSubtypeData(stack, context);
            return data == null ? "" : data.toString();
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry){
        IGuiHelper guiHelper = registry.getJeiHelpers().getGuiHelper();
        fusorRecipeCategory = new FusorRecipeCategory(guiHelper);
        registry.addRecipeCategories(fusorRecipeCategory);

        mfRecipeCategory = new MetalFormerRecipeCategory(guiHelper);
        registry.addRecipeCategories(mfRecipeCategory);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registry)
    {
        registry.addRecipes(fusorRecipeCategory.getRecipeType(), FusorRecipeCategory.loadCraftingRecipes());
        registry.addRecipes(mfRecipeCategory.getRecipeType(), MetalFormerRecipeCategory.loadCraftingRecipes());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        registry.addRecipeCatalyst(fusorRecipeCategory.getBlockStack(), fusorRecipeCategory.getRecipeType());
        registry.addRecipeCatalyst(mfRecipeCategory.getBlockStack(), mfRecipeCategory.getRecipeType());
    }

}
