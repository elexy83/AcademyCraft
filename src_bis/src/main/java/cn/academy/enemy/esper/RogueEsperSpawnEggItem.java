package cn.academy.enemy.esper;

import cn.academy.entity.ACEntities;
import cn.academy.item.ISubItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The spawn egg of the rogue espers. The AcademyCraft tab shows two of them for each power: the egg of an esper (Level 2)
 * and the egg of a gang leader (Level 3). It is the same item, whose entity data asks for the power (Power) and for a
 * leader (SpawnAsLeader), both read by EntityRogueEsper; without data (/give), the power is drawn at random.
 */
public class RogueEsperSpawnEggItem extends SpawnEggItem implements ISubItems {

    private static final int DARK = 0x2B2B33, RANDOM = 0xC8C8D2;

    public RogueEsperSpawnEggItem() {
        super(ACEntities.ROGUE_ESPER, DARK, RANDOM, new Item.Settings());
    }

    /** The egg of an esper, or of a gang leader, with this power. */
    public ItemStack stack(EsperPower power, boolean leader) {
        ItemStack s = new ItemStack(this);
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", Registries.ENTITY_TYPE.getId(ACEntities.ROGUE_ESPER).toString());
        nbt.putString("Power", power.id);
        if (leader) {
            nbt.putBoolean("SpawnAsLeader", true);
        }
        s.set(DataComponentTypes.ENTITY_DATA, NbtComponent.of(nbt));
        return s;
    }

    public static boolean isLeaderEgg(ItemStack s) {
        NbtComponent data = s.get(DataComponentTypes.ENTITY_DATA);
        return data != null && data.copyNbt().getBoolean("SpawnAsLeader");
    }

    /** The power that an egg gives; null: at random. */
    @Nullable
    public static EsperPower power(ItemStack s) {
        NbtComponent data = s.get(DataComponentTypes.ENTITY_DATA);
        return data == null ? null : EsperPowers.byId(data.copyNbt().getString("Power"));
    }

    /** The colors of an egg (layer 0: its shell, 1: its spots): dark with its power's color, the other way for a leader. */
    public static int color(ItemStack s, int layer) {
        EsperPower p = power(s);
        return (layer == 0) == isLeaderEgg(s) ? p == null ? RANDOM : p.color() : DARK;
    }

    /** item.ac_rogue_esper_spawn_egg, item.ac_rogue_esper_leader_spawn_egg, then _(power) if it has one (.name). */
    @Override
    public String getTranslationKey(ItemStack stack) {
        String key = isLeaderEgg(stack) ? "item.ac_rogue_esper_leader_spawn_egg" : super.getTranslationKey(stack);
        EsperPower p = power(stack);
        return p == null ? key : key + "_" + p.id;
    }

    @Override
    public void getSubItems(Consumer<ItemStack> items) {
        for (EsperPower p : EsperPowers.all()) {
            items.accept(stack(p, false));
            items.accept(stack(p, true));
        }
    }

}
