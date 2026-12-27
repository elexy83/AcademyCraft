package cn.academy.enemy;

import cn.academy.ACItems;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.world.Heightmap;

/**
 * The enemies of Academy City (not part of the original mod): the HsPS-15 powered suits (their natural spawning in
 * squads), their revolver shotgun, its shells, a spawn egg. Spec: HSPS15.md.
 */
public final class EnemyContent {

    private EnemyContent() {}

    public static final ItemRevolverShotgun REVOLVER_SHOTGUN = new ItemRevolverShotgun();
    public static final Item SHELL = new Item(new Item.Settings().maxCount(32));
    public static final SpawnEggItem HSPS15_SPAWN_EGG =
            new SpawnEggItem(ACEntities.POWERED_SUIT, 0x5FB86A, 0x3A3C42, new Item.Settings());

    public static void register() {
        ACItems.registerExtra("revolver_shotgun", REVOLVER_SHOTGUN);
        ACItems.registerExtra("anti_barrier_shell", SHELL);
        ACItems.registerExtra("hsps15_spawn_egg", HSPS15_SPAWN_EGG);
        FabricDefaultAttributeRegistry.register(ACEntities.POWERED_SUIT, EntityPoweredSuit.createAttributes());
    }

    /** The natural spawning of the squads; the entity types must be registered first (ACEntities.register). */
    public static void registerSpawns() {
        SpawnRestriction.register(ACEntities.POWERED_SUIT, SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, EntityPoweredSuit::canSpawn);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, ACEntities.POWERED_SUIT, 6, 2, 3);
    }

}
