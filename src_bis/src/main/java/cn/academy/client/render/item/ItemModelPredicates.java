package cn.academy.client.render.item;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.item.ItemEnergyBase;
import cn.academy.item.ItemMatterUnit;
import cn.academy.item.ItemMeta;
import net.minecraft.client.item.ClampedModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Item model predicates (client). 1.12's Item#addPropertyOverride ("energy" of ItemEnergyBase, "frame" of
 * ItemMatterUnit: vanilla namespace, like 1.12's ResourceLocation without domain), and "academy:meta", which selects the
 * model of the 1.12 metadata sub-types (ModelLoader.setCustomModelResourceLocation(item, meta, ...) of the original).
 */
public final class ItemModelPredicates {

    private ItemModelPredicates() {}

    /**
     * 1.21 clamps the item predicates to [0, 1] (ClampedModelPredicateProvider#call): the metadata (0 to 4) and the frame
     * (0 to 3) would all select the "1" override. 1.12's property overrides weren't clamped, like the vanilla
     * custom_model_data predicate of 1.21.
     */
    private static ClampedModelPredicateProvider unclamped(ModelPredicateProvider provider) {
        return new ClampedModelPredicateProvider() {
            @Override
            public float call(ItemStack stack, ClientWorld world, LivingEntity entity, int seed) {
                return provider.call(stack, world, entity, seed);
            }

            @Override
            public float unclampedCall(ItemStack stack, ClientWorld world, LivingEntity entity, int seed) {
                return provider.call(stack, world, entity, seed);
            }
        };
    }

    public static void register() {
        Identifier meta = AcademyCraft.id("meta");
        for (Item item : new Item[] { ACItems.induction_factor, ACItems.mat_core, ACItems.matter_unit,
                ACItems.media_item }) {
            ModelPredicateProviderRegistry.register(item, meta, unclamped((stack, world, entity, seed) -> ItemMeta.get(stack)));
        }

        ModelPredicateProviderRegistry.register(ACItems.matter_unit, Identifier.ofVanilla("frame"),
                unclamped((stack, world, entity, seed) -> ItemMatterUnit.getFrame()));

        for (Item item : Registries.ITEM) {
            if (item instanceof ItemEnergyBase) {
                ModelPredicateProviderRegistry.register(item, Identifier.ofVanilla("energy"),
                        (stack, world, entity, seed) -> ItemEnergyBase.getEnergyProperty(stack));
            }
        }
    }

}
