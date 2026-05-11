package cn.academy.datagen;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricModelProvider;
import net.minecraft.data.client.BlockStateModelGenerator;
import net.minecraft.data.client.ItemModelGenerator;
import net.minecraft.data.client.Models;

public class ACModelProvider extends FabricModelProvider {

    public ACModelProvider(FabricDataOutput output) {
        super(output);
    }

    @Override
    public void generateBlockStateModels(BlockStateModelGenerator blockStateModelGenerator) {
        // Ores
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.CRYSTAL_ORE);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.IMAGSIL_ORE);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.RESO_ORE);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.CONSTRAINT_METAL);

        // Blocks that need basic blockstates (machines will need complex states later, simple for now)
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.NODE_BASIC);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.NODE_STANDARD);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.NODE_ADVANCED);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.MATRIX);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.PHASE_GEN);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.SOLAR_GEN);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.WINDGEN_BASE);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.WINDGEN_MAIN);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.WINDGEN_PILLAR);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.METAL_FORMER);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.IMAG_FUSOR);

        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.MACHINE_FRAME);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.DEV_NORMAL);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.DEV_ADVANCED);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.CAT_ENGINE);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.ABILITY_INTERFERER);
        blockStateModelGenerator.registerSimpleCubeAll(ACBlocks.IMAG_PHASE);
    }

    @Override
    public void generateItemModels(ItemModelGenerator itemModelGenerator) {
        // Materials and Components
        itemModelGenerator.register(ACItems.BRAIN_COMPONENT, Models.GENERATED);
        itemModelGenerator.register(ACItems.CALC_CHIP, Models.GENERATED);
        itemModelGenerator.register(ACItems.DATA_CHIP, Models.GENERATED);
        itemModelGenerator.register(ACItems.INFO_COMPONENT, Models.GENERATED);
        itemModelGenerator.register(ACItems.RESONANCE_COMPONENT, Models.GENERATED);
        itemModelGenerator.register(ACItems.ENERGY_CONVERT_COMPONENT, Models.GENERATED);

        itemModelGenerator.register(ACItems.CRYSTAL_LOW, Models.GENERATED);
        itemModelGenerator.register(ACItems.CRYSTAL_NORMAL, Models.GENERATED);
        itemModelGenerator.register(ACItems.CRYSTAL_PURE, Models.GENERATED);
        itemModelGenerator.register(ACItems.CONSTRAINT_INGOT, Models.GENERATED);
        itemModelGenerator.register(ACItems.CONSTRAINT_PLATE, Models.GENERATED);
        itemModelGenerator.register(ACItems.IMAG_SILICON_INGOT, Models.GENERATED);
        itemModelGenerator.register(ACItems.IMAG_SILICON_PIECE, Models.GENERATED);
        itemModelGenerator.register(ACItems.RESO_CRYSTAL, Models.GENERATED);
        itemModelGenerator.register(ACItems.NEEDLE, Models.GENERATED);
        itemModelGenerator.register(ACItems.WAFER, Models.GENERATED);
        itemModelGenerator.register(ACItems.REINFORCED_IRON_PLATE, Models.GENERATED);

        // Equipment
        itemModelGenerator.register(ACItems.COIN, Models.GENERATED);
        itemModelGenerator.register(ACItems.DEVELOPER_PORTABLE, Models.GENERATED);
        itemModelGenerator.register(ACItems.ENERGY_UNIT, Models.GENERATED);
        itemModelGenerator.register(ACItems.INDUCTION_FACTOR, Models.GENERATED);
        itemModelGenerator.register(ACItems.MAG_HOOK, Models.HANDHELD);
        itemModelGenerator.register(ACItems.MAGNETIC_COIL, Models.GENERATED);
        itemModelGenerator.register(ACItems.MAT_CORE, Models.GENERATED);
        itemModelGenerator.register(ACItems.MATTER_UNIT, Models.GENERATED);
        itemModelGenerator.register(ACItems.MEDIA_ITEM, Models.GENERATED);
        itemModelGenerator.register(ACItems.SILBARN, Models.HANDHELD);
        itemModelGenerator.register(ACItems.TERMINAL_INSTALLER, Models.GENERATED);
        itemModelGenerator.register(ACItems.TUTORIAL, Models.GENERATED);
        itemModelGenerator.register(ACItems.WINDGEN_FAN, Models.GENERATED);
        itemModelGenerator.register(ACItems.LOGO, Models.GENERATED);

        // Apps
        itemModelGenerator.register(ACItems.APP_SKILL_TREE, Models.GENERATED);
        itemModelGenerator.register(ACItems.APP_FREQ_TRANSMITTER, Models.GENERATED);
        itemModelGenerator.register(ACItems.APP_MEDIA_PLAYER, Models.GENERATED);
    }
}
