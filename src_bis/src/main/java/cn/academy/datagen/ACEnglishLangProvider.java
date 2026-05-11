package cn.academy.datagen;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import net.minecraft.registry.RegistryWrapper;

import java.util.concurrent.CompletableFuture;

public class ACEnglishLangProvider extends FabricLanguageProvider {

    public ACEnglishLangProvider(FabricDataOutput dataOutput, CompletableFuture<RegistryWrapper.WrapperLookup> registryLookup) {
        super(dataOutput, "en_us", registryLookup);
    }

    @Override
    public void generateTranslations(RegistryWrapper.WrapperLookup registryLookup, TranslationBuilder translationBuilder) {
        translationBuilder.add("itemGroup.academy.academycraft", "AcademyCraft");

        // Ores
        translationBuilder.add(ACBlocks.CRYSTAL_ORE, "Phase Liquid Crystal Ore");
        translationBuilder.add(ACBlocks.IMAGSIL_ORE, "Imaginary Silicon Ore");
        translationBuilder.add(ACBlocks.RESO_ORE, "Resonant Crystal Ore");
        translationBuilder.add(ACBlocks.CONSTRAINT_METAL, "Constraint Metal");

        // Nodes
        translationBuilder.add(ACBlocks.NODE_BASIC, "Basic Wireless Node");
        translationBuilder.add(ACBlocks.NODE_STANDARD, "Standard Wireless Node");
        translationBuilder.add(ACBlocks.NODE_ADVANCED, "Advanced Wireless Node");

        // Machines
        translationBuilder.add(ACBlocks.MATRIX, "Wireless Imaginary Energy Matrix");
        translationBuilder.add(ACBlocks.PHASE_GEN, "Phase Generator");
        translationBuilder.add(ACBlocks.SOLAR_GEN, "Solar Generator");
        translationBuilder.add(ACBlocks.WINDGEN_BASE, "Wind Generator Base");
        translationBuilder.add(ACBlocks.WINDGEN_MAIN, "Wind Generator Main");
        translationBuilder.add(ACBlocks.WINDGEN_PILLAR, "Wind Generator Pillar");
        translationBuilder.add(ACBlocks.METAL_FORMER, "Metal Former");
        translationBuilder.add(ACBlocks.IMAG_FUSOR, "Imaginary Fusor");

        translationBuilder.add(ACBlocks.MACHINE_FRAME, "Machine Frame");
        translationBuilder.add(ACBlocks.DEV_NORMAL, "Ability Developer");
        translationBuilder.add(ACBlocks.DEV_ADVANCED, "Advanced Ability Developer");
        translationBuilder.add(ACBlocks.CAT_ENGINE, "Cat Engine");
        translationBuilder.add(ACBlocks.ABILITY_INTERFERER, "Ability Interferer");
        translationBuilder.add(ACBlocks.IMAG_PHASE, "Imaginary Phase Liquid");

        // Components
        translationBuilder.add(ACItems.BRAIN_COMPONENT, "Brainwave Analyzer");
        translationBuilder.add(ACItems.CALC_CHIP, "Calculation Chip");
        translationBuilder.add(ACItems.DATA_CHIP, "Data Chip");
        translationBuilder.add(ACItems.INFO_COMPONENT, "Information Component");
        translationBuilder.add(ACItems.RESONANCE_COMPONENT, "Resonance Component");
        translationBuilder.add(ACItems.ENERGY_CONVERT_COMPONENT, "Energy Converter");

        // Materials
        translationBuilder.add(ACItems.CRYSTAL_LOW, "Low Purity Phase Crystal");
        translationBuilder.add(ACItems.CRYSTAL_NORMAL, "Medium Purity Phase Crystal");
        translationBuilder.add(ACItems.CRYSTAL_PURE, "High Purity Phase Crystal");
        translationBuilder.add(ACItems.CONSTRAINT_INGOT, "Constraint Metal Ingot");
        translationBuilder.add(ACItems.CONSTRAINT_PLATE, "Constraint Metal Plate");
        translationBuilder.add(ACItems.IMAG_SILICON_INGOT, "Imaginary Silicon Ingot");
        translationBuilder.add(ACItems.IMAG_SILICON_PIECE, "Imaginary Silicon Piece");
        translationBuilder.add(ACItems.RESO_CRYSTAL, "Resonant Crystal");
        translationBuilder.add(ACItems.NEEDLE, "Needle");
        translationBuilder.add(ACItems.WAFER, "Wafer");
        translationBuilder.add(ACItems.REINFORCED_IRON_PLATE, "Reinforced Iron Plate");

        // Equipment
        translationBuilder.add(ACItems.COIN, "Coin");
        translationBuilder.add(ACItems.DEVELOPER_PORTABLE, "Portable Developer");
        translationBuilder.add(ACItems.ENERGY_UNIT, "Energy Unit");
        translationBuilder.add(ACItems.INDUCTION_FACTOR, "Induction Factor");
        translationBuilder.add(ACItems.MAG_HOOK, "Magnetic Hook");
        translationBuilder.add(ACItems.MAGNETIC_COIL, "Magnetic Coil");
        translationBuilder.add(ACItems.MAT_CORE, "Matrix Core");
        translationBuilder.add(ACItems.MATTER_UNIT, "Matter Unit");
        translationBuilder.add(ACItems.MEDIA_ITEM, "Media Item");
        translationBuilder.add(ACItems.SILBARN, "Silbarn");
        translationBuilder.add(ACItems.TERMINAL_INSTALLER, "Data Terminal");
        translationBuilder.add(ACItems.TUTORIAL, "Tutorial");
        translationBuilder.add(ACItems.WINDGEN_FAN, "Wind Generator Fan");
        translationBuilder.add(ACItems.LOGO, "AcademyCraft Logo");

        // Apps
        translationBuilder.add(ACItems.APP_SKILL_TREE, "App: Skill Tree");
        translationBuilder.add(ACItems.APP_FREQ_TRANSMITTER, "App: Freq Transmitter");
        translationBuilder.add(ACItems.APP_MEDIA_PLAYER, "App: Media Player");
    }
}
