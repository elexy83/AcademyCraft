package cn.academy.item;

import cn.academy.AcademyCraft;
import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Replacement for 1.12 item metadata (damage values used as sub-types): an int data component "academy:meta".
 * Item models pick the variant with the "academy:meta" model predicate (registered client side).
 */
public final class ItemMeta {

    private ItemMeta() {}

    public static ComponentType<Integer> META;

    public static void register() {
        META = Registry.register(Registries.DATA_COMPONENT_TYPE, AcademyCraft.id("meta"),
                ComponentType.<Integer>builder().codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());
    }

    /** ItemStack#getItemDamage / getMetadata of 1.12 */
    public static int get(ItemStack stack) {
        Integer v = stack.get(META);
        return v == null ? 0 : v;
    }

    /** ItemStack#setItemDamage of 1.12 */
    public static void set(ItemStack stack, int meta) {
        if (meta == 0) {
            stack.remove(META);
        } else {
            stack.set(META, meta);
        }
    }

    /** new ItemStack(item, count, meta) of 1.12 */
    public static ItemStack stack(net.minecraft.item.Item item, int count, int meta) {
        ItemStack ret = new ItemStack(item, count);
        set(ret, meta);
        return ret;
    }
}
