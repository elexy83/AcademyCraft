package cn.academy.worldgen;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;

import static cn.academy.AcademyCraft.id;

/**
 * AcademyCraft ore world generation.
 *
 * PlacedFeature JSON files live in:
 *   data/academy/worldgen/placed_feature/<name>.json
 * ConfiguredFeature JSON files live in:
 *   data/academy/worldgen/configured_feature/<name>.json
 *
 * Parameters (matching original Forge 1.12.2):
 *   Crystal Ore:        vein=8, count=12, y=-64..60
 *   Imagsil Ore:        vein=8, count=11, y=-64..60
 *   Reso Ore:           vein=8, count= 9, y=-64..60
 *   Constraint Metal:   vein=8, count=12, y=-64..60
 */
public final class ACWorldGen {

    private ACWorldGen() {}

    public static void register() {
        addOre("crystal_ore");
        addOre("imagsil_ore");
        addOre("reso_ore");
        addOre("constraint_metal");
    }

    private static void addOre(String name) {
        BiomeModifications.addFeature(
                BiomeSelectors.foundInOverworld(),
                GenerationStep.Feature.UNDERGROUND_ORES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id(name))
        );
    }
}
