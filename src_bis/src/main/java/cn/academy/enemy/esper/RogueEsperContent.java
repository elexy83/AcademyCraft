package cn.academy.enemy.esper;

import cn.academy.ACItems;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.BiomeKeys;

/**
 * The rogue espers (not part of the original mod): their spawn egg (and its leader variant), their attributes, their
 * natural spawns (the Overworld's surface at night, in gangs, except the mushroom fields). Spec: ROGUE_ESPER.md.
 */
public final class RogueEsperContent {

    private RogueEsperContent() {}

    /** The weight of their natural spawns (a skeleton: 100) and the size of their gangs. */
    public static final int SPAWN_WEIGHT = 20, GANG_MIN = 1, GANG_MAX = 3;

    public static final RogueEsperSpawnEggItem SPAWN_EGG = new RogueEsperSpawnEggItem();

    public static void register() {
        ACItems.registerExtra("rogue_esper_spawn_egg", SPAWN_EGG);
        FabricDefaultAttributeRegistry.register(ACEntities.ROGUE_ESPER, EntityRogueEsper.createAttributes());
    }

    /** Their natural spawns; the entity types must be registered first (ACEntities.register). */
    public static void registerSpawns() {
        SpawnRestriction.register(ACEntities.ROGUE_ESPER, SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, EntityRogueEsper::canSpawn);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(BiomeSelectors.excludeByKey(BiomeKeys.MUSHROOM_FIELDS)),
                SpawnGroup.MONSTER, ACEntities.ROGUE_ESPER, SPAWN_WEIGHT, GANG_MIN, GANG_MAX);
    }

}
