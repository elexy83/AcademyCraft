package cn.academy.item;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.condition.LootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.entry.EmptyEntry;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.entry.LootPoolEntry;
import net.minecraft.loot.function.ConditionalLootFunction;
import net.minecraft.loot.function.LootFunctionType;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;

import java.util.Arrays;
import java.util.List;

/**
 * Chest loot of the original (LootTableLoadEvent → Fabric's LootTableEvents.MODIFY).
 * <p>
 * The original built two pools in the same static field: the induction factor pool ("name": a random factor, weight
 * 10, against empty 90, 4 rolls) was overwritten by the media pool ("music": a random internal media, weight 10,
 * against empty 90, 1 roll) before the chests were modified, so only the media pool was added. Kept.
 */
public class ACItemAdditionalRegistry {

    public static class ACLootItem
    {
        public SetRandomMeta func = null;
        public Item item = null;
        public int weight = 10;
        public int quality = 1;
        public String name;

        public ACLootItem(){}
        public ACLootItem(String _name, Item _item, SetRandomMeta _func, int _weight, int _quality)
        {
            name = "academy:"+_name;
            item = _item;
            func = _func;
            weight = _weight;
            quality = _quality;
        }
        public static ACLootItem newEmpty(int _weight, int _quality)
        {
            return new ACLootItem("empty", null, null, _weight, _quality);
        }
    }

    private static final List<RegistryKey<LootTable>> DEFAULT_APPEARANCE = Arrays.asList(
            LootTables.ABANDONED_MINESHAFT_CHEST,
            LootTables.DESERT_PYRAMID_CHEST,
            LootTables.JUNGLE_TEMPLE_CHEST,
            LootTables.STRONGHOLD_LIBRARY_CHEST,
            LootTables.SIMPLE_DUNGEON_CHEST);

    private static LootPool.Builder pool;

    /* @StateEventCallback preInit */
    public static void preInit()
    {
        SetRandomMeta.TYPE = Registry.register(Registries.LOOT_FUNCTION_TYPE, AcademyCraft.id("set_random_meta"),
                new LootFunctionType<>(SetRandomMeta.CODEC));

        // stack.setItemDamage(rand.nextInt(4))
        SetRandomMeta func = new SetRandomMeta(List.of(), 4);
        ACLootItem itemFactor = new ACLootItem("induction_factor", ACItems.induction_factor, func, 10, 1);
        ACLootItem itemEmpty = ACLootItem.newEmpty(90,1);
        addLoots("name", 4, 4, itemFactor, itemEmpty);

        // stack.setItemDamage(rand.nextInt(MediaManager.internalMedias().length()))
        SetRandomMeta funcMedia = new SetRandomMeta(List.of(), SetRandomMeta.BOUND_INTERNAL_MEDIAS);
        ACLootItem itemMedia = new ACLootItem("music", ACItems.media_item, funcMedia,
                10,1);
        addLoots("music", 1,1, itemMedia, itemEmpty);

        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> lootLoad(key, tableBuilder));
    }

    public static void addLoots(String poolName, int minValue, int maxValue, ACLootItem... entries)
    {
        LootPool.Builder builder = LootPool.builder()
                .rolls(UniformLootNumberProvider.create(minValue, maxValue))
                .bonusRolls(UniformLootNumberProvider.create(0, 0));
        for(ACLootItem item : entries)
        {
            LootPoolEntry.Builder<?> entry;
            if(item.item!=null)
            {
                entry = ItemEntry.builder(item.item).weight(item.weight).quality(item.quality)
                        .apply(() -> item.func);
            }
            else
            {
                entry = EmptyEntry.builder().weight(item.weight).quality(item.quality);
            }
            builder.with(entry);
        }
        pool = builder;
    }

    private static void lootLoad(RegistryKey<LootTable> key, LootTable.Builder table) {
        for(RegistryKey<LootTable> loc:DEFAULT_APPEARANCE)
        {
            if (key.equals(loc)) {
                table.pool(pool);
                break;
            }
        }
    }

    /** The LootFunctions of the original: setItemDamage(rand.nextInt(bound)), the metadata being {@link ItemMeta}. */
    public static class SetRandomMeta extends ConditionalLootFunction {

        public static final MapCodec<SetRandomMeta> CODEC = RecordCodecBuilder.mapCodec(instance ->
                addConditionsField(instance)
                        .and(Codec.INT.fieldOf("bound").forGetter(f -> f.bound))
                        .apply(instance, SetRandomMeta::new));

        public static LootFunctionType<SetRandomMeta> TYPE;

        /** Bound of the media pool: MediaManager.internalMedias().length(), read when the loot is generated */
        public static final int BOUND_INTERNAL_MEDIAS = -1;

        final int bound;

        SetRandomMeta(List<LootCondition> conditions, int bound) {
            super(conditions);
            this.bound = bound;
        }

        @Override
        public LootFunctionType<SetRandomMeta> getType() {
            return TYPE;
        }

        @Override
        protected ItemStack process(ItemStack stack, LootContext context) {
            int b = bound == BOUND_INTERNAL_MEDIAS ? cn.academy.misc.media.MediaManager.internalMedias().size() : bound;
            ItemMeta.set(stack, context.getRandom().nextInt(b));
            return stack;
        }
    }

}
