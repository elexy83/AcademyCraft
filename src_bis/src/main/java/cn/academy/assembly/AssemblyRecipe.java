package cn.academy.assembly;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.RecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.dynamic.Codecs;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Something the Precision Assembly Unit makes (not part of the original mod, see ASSEMBLY_UNIT.md), read from
 * data/academy/recipe/assembly: any number of each ingredient, its energy, its time in ticks, and who carries its plan (entity
 * types). Without anybody, it needs no plan: the components. The plan of an object is named after its item.
 */
public record AssemblyRecipe(Category category, int order, List<Part> parts, ItemStack result, int energy, int time,
                             List<Identifier> holders) implements Recipe<RecipeInput> {

    /** The sections of the screen. */
    public enum Category implements StringIdentifiable {
        COMPONENTS, CYBORG, ROBOTS, MACHINES;

        public static final Codec<Category> CODEC = StringIdentifiable.createCodec(Category::values);

        @Override
        public String asString() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Text getName() {
            return Text.translatable("ac.assembly.category." + asString());
        }
    }

    /** Some of one ingredient. */
    public record Part(Ingredient ingredient, int count) {

        public static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.DISALLOW_EMPTY_CODEC.fieldOf("ingredient").forGetter(Part::ingredient),
                Codecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Part::count)).apply(i, Part::new));
        public static final PacketCodec<RegistryByteBuf, Part> PACKET_CODEC = PacketCodec.tuple(
                Ingredient.PACKET_CODEC, Part::ingredient, PacketCodecs.VAR_INT, Part::count, Part::new);

        /** One of the items that fit (several: another one every second), as many as needed. */
        public ItemStack example(long second) {
            ItemStack[] all = ingredient.getMatchingStacks();
            return all.length == 0 ? ItemStack.EMPTY : all[(int) Math.floorMod(second, (long) all.length)].copyWithCount(count);
        }
    }

    public static final MapCodec<AssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Category.CODEC.fieldOf("category").forGetter(AssemblyRecipe::category),
            Codec.INT.optionalFieldOf("order", 0).forGetter(AssemblyRecipe::order),
            Part.CODEC.listOf(1, 8).fieldOf("ingredients").forGetter(AssemblyRecipe::parts),
            ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(AssemblyRecipe::result),
            Codecs.NONNEGATIVE_INT.fieldOf("energy").forGetter(AssemblyRecipe::energy),
            Codecs.POSITIVE_INT.fieldOf("time").forGetter(AssemblyRecipe::time),
            Identifier.CODEC.listOf().optionalFieldOf("plan", List.of()).forGetter(AssemblyRecipe::holders)).apply(i, AssemblyRecipe::new));
    public static final PacketCodec<RegistryByteBuf, AssemblyRecipe> PACKET_CODEC = PacketCodec.ofStatic(AssemblyRecipe::write, AssemblyRecipe::read);

    private static void write(RegistryByteBuf buf, AssemblyRecipe r) {
        buf.writeEnumConstant(r.category);
        buf.writeVarInt(r.order);
        Part.PACKET_CODEC.collect(PacketCodecs.toList()).encode(buf, r.parts);
        ItemStack.PACKET_CODEC.encode(buf, r.result);
        buf.writeVarInt(r.energy);
        buf.writeVarInt(r.time);
        buf.writeCollection(r.holders, Identifier.PACKET_CODEC);
    }

    private static AssemblyRecipe read(RegistryByteBuf buf) {
        return new AssemblyRecipe(buf.readEnumConstant(Category.class), buf.readVarInt(), Part.PACKET_CODEC.collect(PacketCodecs.toList()).decode(buf),
                ItemStack.PACKET_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readList(Identifier.PACKET_CODEC));
    }

    public static final RecipeType<AssemblyRecipe> TYPE = new RecipeType<>() {
        @Override
        public String toString() {
            return "academy:assembly";
        }
    };
    public static final RecipeSerializer<AssemblyRecipe> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public MapCodec<AssemblyRecipe> codec() {
            return CODEC;
        }

        @Override
        public PacketCodec<RegistryByteBuf, AssemblyRecipe> packetCodec() {
            return PACKET_CODEC;
        }
    };

    /** Everything the machine can make, in the order of its screen (the same on both sides). */
    public static List<AssemblyRecipe> all(World world) {
        List<AssemblyRecipe> l = new ArrayList<>(world.getRecipeManager().listAllOfType(TYPE).stream().map(RecipeEntry::value).toList());
        l.sort(Comparator.comparing(AssemblyRecipe::category).thenComparingInt(AssemblyRecipe::order).thenComparing(AssemblyRecipe::object));
        return l;
    }

    /** What its plan is the plan of: the item it makes. */
    public Identifier object() {
        return object(result.getItem());
    }

    public static Identifier object(Item item) {
        return Registries.ITEM.getId(item);
    }

    public boolean needsPlan() {
        return !holders.isEmpty();
    }

    // ---- What the game asks: it isn't made in any of its own screens

    @Override
    public boolean matches(RecipeInput input, World world) {
        return false;
    }

    @Override
    public ItemStack craft(RecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        return result.copy();
    }

    @Override
    public boolean fits(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResult(RegistryWrapper.WrapperLookup lookup) {
        return result;
    }

    @Override
    public DefaultedList<Ingredient> getIngredients() {
        return DefaultedList.copyOf(Ingredient.EMPTY, parts.stream().map(Part::ingredient).toArray(Ingredient[]::new));
    }

    @Override
    public boolean isIgnoredInRecipeBook() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return TYPE;
    }

}
