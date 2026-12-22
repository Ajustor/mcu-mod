package com.mcumod.client.datagen;

import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricLanguageProvider;
import net.minecraft.core.HolderLookup;

/** en_us + fr_fr, both written from {@link McuTranslations}. */
public final class McuLanguageProviders {

	private McuLanguageProviders() {
	}

	public static final class English extends FabricLanguageProvider {
		public English(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, "en_us", registries);
		}

		@Override
		public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder t) {
			McuTranslations.ALL.forEach((key, text) -> t.add(key, text.en()));
		}
	}

	public static final class French extends FabricLanguageProvider {
		public French(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
			super(output, "fr_fr", registries);
		}

		@Override
		public void generateTranslations(HolderLookup.Provider registries, TranslationBuilder t) {
			McuTranslations.ALL.forEach((key, text) -> t.add(key, text.fr()));
		}
	}
}
