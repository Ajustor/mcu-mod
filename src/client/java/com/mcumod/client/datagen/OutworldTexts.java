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
		malekith();
	}

	private static void malekith() {
		add("entity.mcu.dark_lance", "Dark Lance", "Lance de matière noire");
		add("entity.mcu.red_wave", "Wave of the Aether", "Vague de l'Éther");
		add("entity.mcu.dark_sphere", "Dark Matter", "Matière noire");
		add("entity.mcu.dark_cruiser", "Ship of the Dark Elves", "Vaisseau des Elfes noirs");
		add("alert.mcu.malekith", "Malekith", "Malekith");
		add("alert.mcu.malekith.text", "Get out of the violet circle: it is about to pull you in", "Sortez du cercle violet : il va vous attirer");
		add("alert.mcu.malekith_2", "The Aether is in him", "L'Éther est en lui");
		add("alert.mcu.malekith_2.text", "Jump over the red waves, leave the red marks. After his greatest blow, strike", "Sautez par-dessus les vagues rouges, quittez les marques rouges. Après son plus grand coup, frappez");
		add("alert.mcu.malekith_3", "Malekith has fallen", "Malekith est tombé");
		add("alert.mcu.malekith_3.text", "The Aether goes back to its altar, for you to take", "L'Éther retourne sur son autel : il est à vous");
		add("speech.mcu.malekith.comes", "What Bor hid here was ours before there was light. Turn back.", "Ce que Bor a caché ici était à nous avant la lumière. Faites demi-tour.");
		add("speech.mcu.malekith.draws", "The Aether hears me. Let the dark come back.", "L'Éther m'entend. Que les ténèbres reviennent.");
		add("speech.mcu.malekith.falls", "You will not keep it... It keeps those who hold it.", "Vous ne le garderez pas... C'est lui qui garde ceux qui le tiennent.");
		add("message.mcu.malekith_started", "Malekith is coming", "Malekith arrive");
		add("message.mcu.malekith_stopped", "Malekith is gone", "Malekith est parti");
		add("message.mcu.malekith_elsewhere", "Only in Svartalfheim", "Seulement à Svartalfheim");
		add("message.mcu.malekith_peaceful", "In a peaceful world, he stays away", "Dans un monde paisible, il ne vient pas");
		add("message.mcu.malekith_already", "He is already here", "Il est déjà là");
		add("message.mcu.malekith_none", "Malekith is not here", "Malekith n'est pas là");
		add("message.mcu.malekith_taken", "The Aether is gone: he has nothing to guard", "L'Éther n'est plus là : il n'a rien à garder");
		add("message.mcu.malekith_far", "Too far from the split stone", "Trop loin de la pierre fendue");
	}
}
