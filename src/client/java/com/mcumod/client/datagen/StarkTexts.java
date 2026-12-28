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

		// What runs on it, and the new element.
		McuTranslations.block("particle_accelerator", "Particle Accelerator", "Accélérateur de particules");
		McuTranslations.item("new_element", "New Element", "Nouvel élément");
		McuTranslations.advancement("new_element", "Howard's Legacy", "L'héritage de Howard", "Make a new element in a particle accelerator", "Créez un nouvel élément dans un accélérateur de particules");
		add("tooltip.mcu.arc_reactor_mark2", "Next: the new element, made in a particle accelerator", "La suite : le nouvel élément, créé dans un accélérateur de particules");
		add("tooltip.mcu.particle_accelerator", "A vibranium ingot, four diamonds and current: the new element", "Un lingot de vibranium, quatre diamants et du courant : le nouvel élément");
		add("tooltip.mcu.new_element", "The heart of the New Element Arc Reactor", "Le cœur du réacteur Arc au nouvel élément");
		add("tooltip.mcu.armor_gantry", "Needs current to put a suit on, none to take it off", "Demande du courant pour enfiler une armure, pas pour la retirer");
		add("tooltip.mcu.oxygen_compressor", "Needs current to fill bottles", "Demande du courant pour remplir les bouteilles");
		add("message.mcu.no_current", "No current: plug in an Arc Generator", "Pas de courant : branchez un générateur Arc");
		add("message.mcu.gantry_lacks", "Not enough current: %s FE missing, plug in an Arc Generator", "Courant insuffisant : il manque %s FE, branchez un générateur Arc");
		add("message.mcu.gantry_undresses", "%s FE missing: the suit comes off", "Il manque %s FE : l'armure se retire");
		add("message.mcu.accelerator.needs", "Vibranium: %s/1 · Diamonds: %s/4", "Vibranium : %s/1 · Diamants : %s/4");
		add("message.mcu.accelerator.progress", "New element: %s%%", "Nouvel élément : %s %%");
		add("message.mcu.accelerator.rate", "%s FE/t", "%s FE/tic");
		add("message.mcu.accelerator.held", "Held by a redstone signal", "Arrêté par un signal de redstone");
		add("message.mcu.accelerator.ready", "The new element is ready: take it with an empty hand", "Le nouvel élément est prêt : prenez-le à main vide");
	}
}
