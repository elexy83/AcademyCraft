package cn.academy.worldgen;

import cn.academy.AcademyCraft;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;

/**
 * This is the main registry of all the crafting materials. Oredict name and
 * Recipe script names are all provided here.
 *
 * @author WeAthFolD, Shielian, KS
 * <p>
 * 1.21: the IWorldGenerators of the original (ACWorldGen: ores, PhaseLiquidGenerator: phase liquid lakes, overworld
 * only) are features added to the overworld biomes. The ores are data
 * (data/academy/worldgen/{configured,placed}_feature: CustomWorldGen(new WorldGenMinable(ore, size), yLimit 60,
 * count) → minecraft:ore in stone (BlockMatcher.forBlock(STONE): stone and its 1.12 variants granite / diorite /
 * andesite), count per chunk, y in [0, 60)); the lakes are {@link WorldGenPhaseLiq}.
 */
public class WorldGenInit {

    // CONFIGS
    public static boolean GENERATE_ORES, GENERATE_PHASE_LIQUID;

    public static final WorldGenPhaseLiq PHASE_LIQUID_LAKE = new WorldGenPhaseLiq();

    private static final String[] ORES = { "reso_ore", "constraint_metal", "crystal_ore", "imagsil_ore" };

    /** preInit (generators) and init (config) of the original. Called after the config is loaded. */
    public static void init() {
        GENERATE_ORES = AcademyCraft.config.getBoolean("genOres", "generic", true, "Whether the ores will be generated in overworld.");
        GENERATE_PHASE_LIQUID = AcademyCraft.config.getBoolean("genPhaseLiquid", "generic", true, "Whether phase liquid will be generated in overworld.");

        Registry.register(Registries.FEATURE, AcademyCraft.id("phase_liquid_lake"), PHASE_LIQUID_LAKE);

        if (GENERATE_ORES) {
            for (String ore : ORES) {
                BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES,
                        RegistryKey.of(RegistryKeys.PLACED_FEATURE, AcademyCraft.id(ore)));
            }
        }
        // GENERATE_PHASE_LIQUID is checked by the feature, like the original generator
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.LAKES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, AcademyCraft.id("phase_liquid_lake")));
    }

}
