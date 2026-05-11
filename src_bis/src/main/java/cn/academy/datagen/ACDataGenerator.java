package cn.academy.datagen;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class ACDataGenerator implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator fabricDataGenerator) {
        FabricDataGenerator.Pack pack = fabricDataGenerator.createPack();

        pack.addProvider(ACModelProvider::new);
        pack.addProvider(ACBlockLootTableProvider::new);
        pack.addProvider(ACEnglishLangProvider::new);
        pack.addProvider(ACRecipeProvider::new);
    }
}
