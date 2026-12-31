package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of those one meets on Morag and among the Dark Elves. */
final class OutworldTexts {

	private OutworldTexts() {
	}

	static void write() {
		add("entity.mcu.korath", "Korath", "Korath");
		add("entity.mcu.sakaaran", "Sakaaran Soldier", "Soldat sakaarien");
		add("entity.mcu.malekith", "Malekith", "Malekith");
		add("entity.mcu.dark_elf", "Dark Elf", "Elfe noir");
	}
}
