package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the Stark machines and the current they run on. */
final class StarkTexts {

	private StarkTexts() {
	}

	static void write() {
		McuTranslations.block("arc_generator", "Arc Generator", "Générateur Arc");
		McuTranslations.block("stark_cable", "Power Cable", "Câble électrique");
		add("message.mcu.arc_generator.output", "%s FE/t taken out of %s", "%s FE/tic utilisés sur %s");
	}
}
