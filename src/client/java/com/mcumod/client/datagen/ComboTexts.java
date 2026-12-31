package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the team combos: a name, and one line said to both as it goes off. */
final class ComboTexts {

	private ComboTexts() {
	}

	static void write() {
		add("combo.mcu.announce", "%s: %s", "%s : %s");
		combo("overcharge", "Overcharge", "the lightning leaves through the suit", "Surcharge", "la foudre ressort par l'armure");
		combo("gong", "Gong", "the shield rings under the hammer", "Gong", "le bouclier résonne sous le marteau");
		combo("fan", "Fan", "the shield spreads the beam", "Éventail", "le bouclier disperse le rayon");
		combo("springboard", "Springboard", "the shield throws you up", "Tremplin", "le bouclier vous projette dans les airs");
		combo("thunder", "Thunder", "the clap carries the lightning along", "Tonnerre", "le claquement de mains propage la foudre");
		combo("vice", "Vice", "bound, they take the whole blow", "Étau", "entravée, la cible encaisse tout le coup");
		combo("double_hit", "Double hit", "the weapon finds the stunned one by itself", "Doublé", "l'arme trouve seule la cible paralysée");
		combo("charged_web", "Charged web", "the lightning runs along the threads", "Toile sous tension", "la foudre court le long des fils");
		combo("given_back", "Energy given back", "the suit returns the blow it was given", "Énergie rendue", "la combinaison restitue le coup reçu");
		combo("passenger", "Passenger", "back to full size before the ground", "Passager", "taille normale retrouvée avant le sol");
		add("message.mcu.shoulder", "%s is on your shoulder. Crouch on the ground to put them down.", "%s est sur votre épaule. Accroupissez-vous au sol pour le faire descendre.");
		combo("assault", "Coordinated assault", "the last blow staggers", "Assaut coordonné", "le dernier coup fait chanceler");
	}

	private static void combo(String id, String name, String line, String nom, String ligne) {
		add("combo.mcu." + id, name, nom);
		add("combo.mcu." + id + ".text", line, ligne);
	}
}
