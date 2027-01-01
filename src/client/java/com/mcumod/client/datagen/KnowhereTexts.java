package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;
import static com.mcumod.client.datagen.McuTranslations.block;

/** What one reads and hears at Knowhere. */
final class KnowhereTexts {

	private KnowhereTexts() {
	}

	static void write() {
		add("planet.mcu.knowhere", "Knowhere", "Knowhere");
		add("dimension.mcu.mcu.knowhere", "Knowhere", "Knowhere");
		add("biome.mcu.knowhere", "Knowhere", "Knowhere");
		block("celestial_bone", "Celestial Bone", "Os céleste");
		block("worn_celestial_bone", "Worn Celestial Bone", "Os céleste usé");
		block("celestial_marrow", "Celestial Marrow", "Moelle céleste");
		block("dock_plate", "Dock Plate", "Plaque de quai");
		block("salvaged_plate", "Salvaged Hull Plate", "Tôle de récupération");
		block("rusty_salvaged_plate", "Rusty Salvaged Hull Plate", "Tôle de récupération rouillée");
		block("bounty_board", "Bounty Board", "Tableau des primes");
	}
}
