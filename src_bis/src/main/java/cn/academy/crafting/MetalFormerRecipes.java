package cn.academy.crafting;

import cn.academy.block.tileentity.TileMetalFormer.Mode;
import cn.academy.item.ItemMeta;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.s11n.network.NetworkS11n.ContextException;
import cn.lambdalib2.s11n.network.NetworkS11n.NetS11nAdaptor;
import io.netty.buffer.ByteBuf;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the ore dictionary recipes come from tags, known once the server has loaded its data (see MFIFRecipes), so
 * the client's list can differ from the server's: a recipe is sent over the network by content (mode, input, output)
 * instead of by its index. The 1.12 metadata comparisons use {@link ItemMeta}.
 */
public enum MetalFormerRecipes {
    INSTANCE;

    public static class RecipeObject {
        private int id = -1;

        public final Mode mode;
        public final ItemStack input;
        public final ItemStack output;

        private RecipeObject(ItemStack _input, ItemStack _output, Mode _mode) {
            input = _input;
            output = _output;
            mode = _mode;
        }

        public boolean accepts(ItemStack stack, Mode mode2) {
            return  stack != null &&
                    mode == mode2 &&
                    input.getItem() == stack.getItem() &&
                    input.getCount() <= stack.getCount() &&
                    ItemMeta.get(input) == ItemMeta.get(stack);
        }

        private boolean sameAs(RecipeObject other) {
            return mode == other.mode && ItemStack.areEqual(input, other.input) && ItemStack.areEqual(output, other.output);
        }
    }

    /** Replaced as a whole when the ore dictionary recipes are rebuilt (read by both logical sides in singleplayer). */
    private volatile List<RecipeObject> objects = new ArrayList<>();

    /** Number of recipes added in code (before the ore dictionary ones). */
    private int fixedCount;

    public void add(ItemStack in, ItemStack out, Mode mode) {
        List<RecipeObject> list = new ArrayList<>(objects);
        add(list, in, out, mode);
        objects = list;
    }

    private static void add(List<RecipeObject> list, ItemStack in, ItemStack out, Mode mode) {
        RecipeObject add = new RecipeObject(in, out, mode);
        add.id = list.size();
        list.add(add);
    }

    /** Ends the recipes added in code: the next ones are the ore dictionary recipes. */
    void markFixed() {
        fixedCount = objects.size();
    }

    /** Replaces the ore dictionary recipes. */
    void setOreDictRecipes(List<Object[]> recipes) {
        List<RecipeObject> list = new ArrayList<>(objects.subList(0, fixedCount));
        for (Object[] r : recipes) {
            add(list, (ItemStack) r[0], (ItemStack) r[1], (Mode) r[2]);
        }
        objects = list;
    }

    public RecipeObject getRecipe(ItemStack input, Mode mode) {
        for(RecipeObject recipe : objects) {
            if(recipe.accepts(input, mode))
                return recipe;
        }
        return null;
    }

    public List<RecipeObject> getAllRecipes() {
        return objects;
    }

    /* @StateEventCallback */
    public static void _init() {
        NetworkS11n.addDirect(RecipeObject.class, new NetS11nAdaptor<RecipeObject>() {
            @Override
            public void write(ByteBuf buf, RecipeObject obj) {
                buf.writeByte(obj.mode.ordinal());
                NetworkS11n.serializeWithHint(buf, obj.input, ItemStack.class);
                NetworkS11n.serializeWithHint(buf, obj.output, ItemStack.class);
            }

            @Override
            public RecipeObject read(ByteBuf buf) throws ContextException {
                Mode mode = Mode.values()[buf.readByte()];
                ItemStack input = NetworkS11n.deserializeWithHint(buf, ItemStack.class);
                ItemStack output = NetworkS11n.deserializeWithHint(buf, ItemStack.class);
                RecipeObject received = new RecipeObject(input, output, mode);
                for (RecipeObject r : INSTANCE.objects) {
                    if (r.sameAs(received)) {
                        return r;
                    }
                }
                return received;
            }
        });
    }

}
