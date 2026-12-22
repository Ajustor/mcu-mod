package com.mcumod.client.datagen;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

/**
 * Datagen entrypoint ({@code ./gradlew runDatagen}). Output goes to {@code src/main/generated}, which is committed
 * and packaged as a resource folder. Never hand-edit generated files: change the provider and re-run.
 */
public final class McuDataGenerator implements DataGeneratorEntrypoint {

	@Override
	public void onInitializeDataGenerator(FabricDataGenerator generator) {
		FabricDataGenerator.Pack pack = generator.createPack();
		pack.addProvider(McuModelProvider::new);
		pack.addProvider(McuRecipeProvider::new);
		pack.addProvider(McuItemTagProvider::new);
		pack.addProvider(McuBlockTagProvider::new);
		pack.addProvider(McuBlockLootProvider::new);
		pack.addProvider(McuAdvancementProvider::new);
		pack.addProvider(McuLanguageProviders.English::new);
		pack.addProvider(McuLanguageProviders.French::new);
	}
}
