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
		add("screen.mcu.breacher_open", "Open", "Ouvrir");
		add("screen.mcu.breacher_close", "Close", "Fermer");
		add("screen.mcu.breacher_here", "You are here", "Vous êtes ici");
		add("screen.mcu.breacher_known", "Already opened", "Déjà ouvert");
		add("screen.mcu.breacher_unknown", "Never opened", "Jamais ouvert");
		add("screen.mcu.breacher_charge", "Charge: %s%%", "Charge : %s %%");
		add("screen.mcu.breacher_holds", "Holds %s s", "Tient %s s");
		add("screen.mcu.breacher_ready_now", "Ready to open the way to universe %s", "Prêt à ouvrir vers l'univers %s");
		add("screen.mcu.breacher_weak_now", "Not enough current: fill it up to the white mark", "Pas assez de courant : remplissez jusqu'au trait blanc");
		add("screen.mcu.breacher_room_now", "Needs room in front: three blocks wide, three high", "Il faut de la place devant : trois blocs de large, trois de haut");
		add("screen.mcu.breacher_elsewhere_now", "It only opens from the surface of an Earth", "Il n'ouvre que depuis la surface d'une Terre");
		add("screen.mcu.breacher_spins_now", "Opening the way to universe %s…", "Ouverture vers l'univers %s…");
		add("screen.mcu.breacher_open_now", "The way to universe %s is open", "Le passage vers l'univers %s est ouvert");
		add("message.mcu.breacher_room", "It needs room in front of it: three blocks wide, three high", "Il faut de la place devant lui : trois blocs de large, trois de haut");
		add("message.mcu.breacher_unreachable", "Nowhere to come out on the other side: try from another place", "Nulle part où sortir de l'autre côté : essayez d'un autre endroit");
		add("message.mcu.breacher_weak", "Not enough current: the way closes", "Plus assez de courant : le passage se ferme");
		add("entity.mcu.sky_rift", "Rift", "Faille");
		add("message.mcu.rift_opens", "The sky tears open: there is a way through below", "Le ciel se déchire : un passage s'ouvre en dessous");
		add("message.mcu.rift_closes", "The rift is closing: thirty seconds left", "La faille se referme : plus que trente secondes");
		add("message.mcu.rift_unsnapped", "The sky holds: nobody has snapped their fingers yet", "Le ciel tient bon : personne n'a encore claqué des doigts");
		add("message.mcu.rift_nowhere", "No room for a rift here, or there is one already", "Pas de place pour une faille ici, ou il y en a déjà une");
		add("message.mcu.snap_universe", "The six only answer together when they all come from the universe you are in", "Les six ne répondent ensemble que si toutes viennent de l'univers où vous êtes");
		add("message.mcu.stone_foreign", "This stone belongs to another universe: it cannot be set there", "Cette Pierre vient d'un autre univers : elle ne peut pas être posée ici");
		add("tooltip.mcu.stone_universe", "From universe %s", "De l'univers %s");
	}
}
