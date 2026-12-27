package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the invasion of New York: the alerts, the machine, the Chitauri and what they leave. */
final class InvasionTexts {

	private InvasionTexts() {
	}

	static void write() {
		add("alert.mcu.invasion", "Chitauri invasion", "Invasion chitaurie");
		add("alert.mcu.invasion.text", "The Tesseract is waking up. Get ready.", "Le Tesseract s'éveille. Préparez-vous.");
		add("alert.mcu.invasion.far", "The Tesseract is waking up, %s blocks to the %s", "Le Tesseract s'éveille, à %s blocs vers %s");
		add("direction.mcu.0", "south", "le sud");
		add("direction.mcu.1", "west", "l'ouest");
		add("direction.mcu.2", "north", "le nord");
		add("direction.mcu.3", "east", "l'est");
		add("alert.mcu.invasion_open", "The sky is opening", "Le ciel s'ouvre");
		add("alert.mcu.invasion_open.text", "The Chitauri are coming through", "Les Chitauris arrivent");
		add("alert.mcu.invasion_leviathan", "Leviathan", "Léviathan");
		add("alert.mcu.invasion_leviathan.text", "It roars before it dives: move aside", "Il rugit avant de plonger : écartez-vous");
		add("alert.mcu.invasion_hold", "Close the portal", "Fermez le portail");
		add("alert.mcu.invasion_hold.text", "Loki's scepter, with its stone, on the machine", "Le sceptre de Loki, avec sa pierre, sur la machine");
		add("alert.mcu.invasion_over", "The portal is closed", "Le portail est fermé");
		add("alert.mcu.invasion_over.text", "The Chitauri fall where they stand", "Les Chitauris s'effondrent sur place");
		add("event.mcu.invasion", "The portal is opening", "Le portail s'ouvre");
		add("event.mcu.invasion_wave", "Chitauri invasion: wave %s of %s", "Invasion chitaurie : vague %s sur %s");
		add("event.mcu.invasion_last", "Last wave: the portal can be closed", "Dernière vague : le portail peut être fermé");
		add("event.mcu.invasion_hold", "Close the portal with Loki's scepter", "Fermez le portail avec le sceptre de Loki");

		add("block.mcu.portal_device", "Portal Device", "Machine du portail");
		add("message.mcu.portal_empty", "The machine is empty: it needs the Tesseract", "La machine est vide : il lui faut le Tesseract");
		add("message.mcu.portal_ready", "The Tesseract is in place. Sneak and use to take it back.", "Le Tesseract est en place. Accroupissez-vous et cliquez pour le reprendre.");
		add("message.mcu.portal_sure", "This calls an army. Use again to open the portal.", "Vous allez appeler une armée. Cliquez encore pour ouvrir le portail.");
		add("message.mcu.portal_not_yet", "You do not know how to start it yet", "Vous ne savez pas encore la mettre en marche");
		add("message.mcu.portal_already", "A portal is already open in this world", "Un portail est déjà ouvert dans ce monde");
		add("message.mcu.portal_peaceful", "Nothing answers in Peaceful difficulty", "Rien ne répond en difficulté Paisible");
		add("message.mcu.portal_elsewhere", "The portal only opens in the sky of the Overworld", "Le portail ne s'ouvre que dans le ciel de la Surface");
		add("message.mcu.portal_covered", "The machine needs the open sky above it", "La machine doit être à ciel ouvert");
		add("message.mcu.portal_too_strong", "The beam is too strong: hold until the last wave", "Le rayon est trop puissant : tenez jusqu'à la dernière vague");
		add("message.mcu.portal_needs_scepter", "Only Loki's scepter, with its stone, can cut the beam", "Seul le sceptre de Loki, avec sa pierre, peut couper le rayon");
		add("message.mcu.portal_scepter_empty", "The scepter has lost its stone", "Le sceptre a perdu sa pierre");
		add("message.mcu.portal_repels", "The portal throws you back", "Le portail vous repousse");

		add("item.mcu.chitauri_metal", "Chitauri Metal", "Métal chitauri");
		add("tooltip.mcu.chitauri_metal", "Mends Chitauri weapons, and builds a portal device", "Répare les armes chitauries, et sert à la machine du portail");
		add("item.mcu.chitauri_rifle", "Chitauri Rifle", "Fusil chitauri");
		add("item.mcu.chitauri_lance", "Chitauri Lance", "Lance chitaurie");
		add("item.mcu.leviathan_trophy", "Leviathan Trophy", "Trophée de Léviathan");
		add("tooltip.mcu.leviathan_trophy", "To hang in an item frame", "À accrocher dans un cadre");
		add("entity.mcu.chitauri_soldier", "Chitauri Soldier", "Soldat chitauri");
		add("entity.mcu.chitauri_lancer", "Chitauri Lancer", "Lancier chitauri");
		add("entity.mcu.chitauri_chariot", "Chitauri Chariot", "Char chitauri");
		add("entity.mcu.leviathan", "Leviathan", "Léviathan");
		add("entity.mcu.leviathan_part", "Leviathan", "Léviathan");

		add("gamerule.mcu.spontaneous_invasions", "Unexpected invasions", "Invasions spontanées");
		add("gamerule.mcu.spontaneous_invasions.description", "On rare occasions, a portal opens far from those who have already closed one", "De rares portails s'ouvrent à distance de ceux qui en ont déjà fermé un");
		add("gamerule.mcu.event_damage", "Events damage buildings", "Les événements abîment les constructions");
		add("gamerule.mcu.event_damage.description", "Diving Leviathans break glass, leaves and other fragile blocks", "Les Léviathans qui plongent brisent le verre, les feuilles et autres blocs fragiles");

		McuTranslations.advancement("leviathan", "Party's Over", "La fête est finie", "Bring down a Leviathan and keep its skull", "Abattez un Léviathan et gardez son crâne");
	}
}
