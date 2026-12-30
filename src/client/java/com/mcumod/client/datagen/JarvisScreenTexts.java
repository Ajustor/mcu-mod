package com.mcumod.client.datagen;

/** What the screen of a JARVIS server says. The words for the machines and for the answers of the server are in {@link StarkTexts}. */
final class JarvisScreenTexts {

	private JarvisScreenTexts() {
	}

	static void write() {
		add("on", "On", "Allumé");
		add("reserve", "On reserve, %s s", "Sur réserve, %s s");
		add("off", "Off", "Éteint");

		add("devices", "Devices (%s)", "Appareils (%s)");
		add("no_device", "Nothing is joined to it yet: link relays, sensors and speakers to this server with Stark power cables.",
				"Rien n'y est encore branché : reliez des relais, des capteurs et des enceintes à ce serveur avec des câbles électriques Stark.");
		add("none_of_that_name", "No device of that name", "Aucun appareil de ce nom");
		add("left_out", "Left out: %s. A server has room for %s relays and sensors.", "En trop : %s. Un serveur gère %s relais et capteurs.");
		add("find", "Find by name", "Chercher par nom");
		add("away", "out of reach", "hors de portée");
		add("unreadable", "cannot be read", "illisible");
		add("nothing", "nothing to read", "rien à lire");
		add("no_current", "no current", "sans courant");
		add("percent", "%s %%", "%s %%");
		add("overstressed", "Overstressed", "Surcharge");
		add("damaged", "Damaged, %s %%", "Abîmée %s %%");
		add("empty", "Empty", "Vide");
		add("line_lacks", "Ingredients missing", "Ingrédients manquants");
		add("listens", "listening", "à l'écoute");
		add("switch", "Switch: %s", "Basculer : %s");
		add("mode", "Mode", "Mode");
		add("mode.lever", "Lever", "Levier");
		add("mode.pulse", "Pulse", "Impulsion");
		add("mode.level", "Level", "Niveau");
		add("length", "Length", "Durée");
		add("shorter", "Shorter", "Plus court");
		add("longer", "Longer", "Plus long");
		add("seconds", "%s s", "%s s");
		add("level", "Level", "Niveau");
		add("leaves", "On departure", "Au départ");
		add("returns", "On return", "Au retour");
		add("previous", "Previous routine", "Routine précédente");
		add("next", "Next routine", "Routine suivante");
		add("none", "None", "Aucune");

		// With the name of the assistant.
		add("name", "Name", "Nom");
		add("rename", "Rename", "Renommer");
		add("heard", "%s can hear it", "%s l'entend");
		add("unheard", "%s does not know “%s”: type it with /jarvis, or pick a common word", "%s ne connaît pas « %s » : tapez-le avec /jarvis, ou choisissez un mot courant");
		add("taken", "%s already takes this name for something else", "%s comprend déjà autre chose par ce nom");
		add("no_ears", "Voice recognition is not installed: use /jarvis", "La reconnaissance vocale n'est pas installée : utilisez /jarvis");
		add("reading", "Reading the dictionary…", "Lecture du dictionnaire…");
		add("instead", "%s?", "%s ?");

		add("access", "Access", "Accès");
		add("owner", "Owner: %s", "Propriétaire : %s");
		add("dismiss", "Remove %s", "Retirer %s");
		add("assistant", "Assistant", "Assistant");
		add("rights", "Allowed people command the base, not your suits.", "Les personnes autorisées commandent la base, pas vos armures.");

		add("routines", "Routines", "Routines");
		add("routines_count", "Routines (%s)", "Routines (%s)");
		add("no_routine", "No routines.", "Aucune routine.");
		add("new_routine", "+ New routine", "+ Nouvelle routine");
		add("routines_full", "A base has room for %s routines, no more.", "Une base garde %s routines, pas plus.");
		add("action", "1 action", "1 action");
		add("actions", "%s actions", "%s actions");
		add("run", "Run", "Lancer");
		add("back", "Back", "Retour");
		add("add", "+ Add an action", "+ Ajouter une action");
		add("up", "Move up", "Monter");
		add("down", "Move down", "Descendre");
		add("remove", "Remove", "Retirer");
		add("save", "Save", "Enregistrer");
		add("delete", "Delete", "Supprimer");
		add("sure", "Confirm?", "Confirmer ?");
		add("unsaved", "Not saved: once more to leave it so", "Non enregistré : recommencez pour quitter ainsi");
		add("do.on", "Turn on", "Allumer");
		add("do.off", "Turn off", "Éteindre");
		add("do.toggle", "Switch", "Inverser");
		add("do.level", "Set", "Régler");
		add("do.suit_call", "Call", "Appeler");
		add("do.suit_home", "Send back", "Renvoyer");
		add("do.suit_protect", "Protect", "Protéger");
		add("first_suit", "the first one ready", "la première prête");
		add("gone", "relay gone", "relais disparu");
		add("owner_only", "owner only", "propriétaire seulement");
	}

	private static void add(String key, String en, String fr) {
		McuTranslations.add("screen.mcu.jarvis_" + key, en, fr);
	}
}
