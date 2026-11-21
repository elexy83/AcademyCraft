package cn.academy.crafting;

import cn.academy.AcademyCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.dynamic.Codecs;

/**
 * A shaped crafting recipe whose result count may exceed the item's max stack size.
 * <p>
 * 1.12 recipes accepted such results (e.g. 2 or 4 energy units, which don't stack); 1.21's recipe JSON validates the
 * result count. This type reads a vanilla shaped recipe plus "result_count", the count of the original, and builds a
 * vanilla ShapedRecipe (sent to the clients as one).
 */
public final class OversizedShapedRecipeSerializer implements RecipeSerializer<ShapedRecipe> {

    public static final OversizedShapedRecipeSerializer INSTANCE = new OversizedShapedRecipeSerializer();

    private static final MapCodec<ShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RecipeSerializer.SHAPED.codec().forGetter(recipe -> recipe),
            Codecs.POSITIVE_INT.fieldOf("result_count").forGetter(recipe -> recipe.getResult(null).getCount())
    ).apply(instance, (recipe, count) -> {
        recipe.getResult(null).setCount(count);
        return recipe;
    }));

    private OversizedShapedRecipeSerializer() {}

    public static void register() {
        Registry.register(Registries.RECIPE_SERIALIZER, AcademyCraft.id("crafting_shaped_oversized"), INSTANCE);
    }

    @Override
    public MapCodec<ShapedRecipe> codec() {
        return CODEC;
    }

    @Override
    public PacketCodec<RegistryByteBuf, ShapedRecipe> packetCodec() {
        return RecipeSerializer.SHAPED.packetCodec();
    }

}
