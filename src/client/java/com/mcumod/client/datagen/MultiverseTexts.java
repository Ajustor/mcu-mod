package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the other universes, and of the machine that leads there. */
final class MultiverseTexts {

	private MultiverseTexts() {
	}

	static void write() {
		McuTranslations.block("universe_breacher", "Universe Breacher", "Perceur d'univers");
		add("tooltip.mcu.universe_breacher", "Needs a lot of current to open a way, a little to keep it open", "Demande beaucoup de courant pour ouvrir un passage, et peu pour le garder ouvert");
		add("message.mcu.universe", "Universe %s", "Univers %s");
		add("message.mcu.breacher_elsewhere", "It only opens from the surface of an Earth", "Il n'ouvre que depuis la surface d'une Terre");
		add("message.mcu.breacher_aim", "Leads to universe %s. Charge: %s%%", "Mène à l'univers %s. Charge : %s %%");
		add("message.mcu.breacher_charges", "Charge: %s%%. It opens at %s%%. Crouch and click to choose the universe", "Charge : %s %%. Il ouvre à %s %%. Accroupi, un clic choisit l'univers");
		add("message.mcu.breacher_room", "It needs room in front of it: three blocks wide, three high", "Il faut de la place devant lui : trois blocs de large, trois de haut");
		add("message.mcu.breacher_spins", "Opening the way to universe %s…", "Ouverture du passage vers l'univers %s…");
		add("message.mcu.breacher_unreachable", "Nowhere to come out on the other side: try from another place", "Nulle part où sortir de l'autre côté : essayez d'un autre endroit");
		add("message.mcu.breacher_weak", "Not enough current: the way closes", "Plus assez de courant : le passage se ferme");
		add("message.mcu.snap_universe", "The six only answer together when they all come from the universe you are in", "Les six ne répondent ensemble que si toutes viennent de l'univers où vous êtes");
		add("message.mcu.stone_foreign", "This stone belongs to another universe: it cannot be set there", "Cette Pierre vient d'un autre univers : elle ne peut pas être posée ici");
		add("tooltip.mcu.stone_universe", "From universe %s", "De l'univers %s");
	}
}
