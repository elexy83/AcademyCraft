package cn.academy.datagen;

import cn.academy.ACBlocks;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootTableProvider;
import net.minecraft.registry.RegistryWrapper;

import java.util.concurrent.CompletableFuture;

public class ACBlockLootTableProvider extends FabricBlockLootTableProvider {

    public ACBlockLootTableProvider(FabricDataOutput dataOutput, CompletableFuture<RegistryWrapper.WrapperLookup> registryLookup) {
        super(dataOutput, registryLookup);
    }

    @Override
    public void generate() {
        // Ores (TODO: drop items instead of blocks for some ores)
        addDrop(ACBlocks.CRYSTAL_ORE);
        addDrop(ACBlocks.IMAGSIL_ORE);
        addDrop(ACBlocks.RESO_ORE);
        addDrop(ACBlocks.CONSTRAINT_METAL);

        // Machines
        addDrop(ACBlocks.NODE_BASIC);
        addDrop(ACBlocks.NODE_STANDARD);
        addDrop(ACBlocks.NODE_ADVANCED);
        addDrop(ACBlocks.MATRIX);
        addDrop(ACBlocks.PHASE_GEN);
        addDrop(ACBlocks.SOLAR_GEN);
        addDrop(ACBlocks.WINDGEN_BASE);
        addDrop(ACBlocks.WINDGEN_MAIN);
        addDrop(ACBlocks.WINDGEN_PILLAR);
        addDrop(ACBlocks.METAL_FORMER);
        addDrop(ACBlocks.IMAG_FUSOR);

        addDrop(ACBlocks.MACHINE_FRAME);
        addDrop(ACBlocks.DEV_NORMAL);
        addDrop(ACBlocks.DEV_ADVANCED);
        addDrop(ACBlocks.CAT_ENGINE);
        addDrop(ACBlocks.ABILITY_INTERFERER);
        addDrop(ACBlocks.IMAG_PHASE);
    }
}
