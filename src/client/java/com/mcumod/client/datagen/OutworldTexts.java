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
		korath();
	}

	private static void korath() {
		add("alert.mcu.korath_lands", "Somebody has landed", "Quelqu'un s'est posé");
		add("alert.mcu.korath_lands.text", "Engines, somewhere outside. They are coming for the Orb", "Des moteurs, quelque part dehors. On vient chercher l'Orbe");
		add("alert.mcu.korath_2", "His implants light up", "Ses implants s'allument");
		add("alert.mcu.korath_2.text", "When a shield covers his back, strike from the front or wait", "Quand un bouclier couvre son dos, frappez de face ou attendez");
		add("alert.mcu.korath_3", "The hunter has fallen", "Le chasseur est tombé");
		add("alert.mcu.korath_3.text", "His men run. The Orb stays with you", "Ses hommes s'enfuient. L'Orbe reste avec vous");
		add("story.mcu.korath.comes", "The Orb. On the ground, and step back. My master has waited long enough.", "L'Orbe. Par terre, et reculez. Mon maître a assez attendu.");
		add("story.mcu.korath.half", "Enough of this. Everybody, on them!", "Ça suffit. Tous sur eux !");
		add("story.mcu.korath.falls", "Nobody told me... who you were.", "Personne ne m'avait dit... qui vous étiez.");
		add("message.mcu.korath_started", "Korath is on his way to Morag", "Korath est en route pour Morag");
		add("message.mcu.korath_stopped", "Korath has left Morag. He comes back if somebody takes the Orb", "Korath a quitté Morag. Il revient si quelqu'un prend l'Orbe");
		add("message.mcu.korath_gone", "Korath counts as beaten in this world", "Korath est compté comme vaincu dans ce monde");
	}
}
