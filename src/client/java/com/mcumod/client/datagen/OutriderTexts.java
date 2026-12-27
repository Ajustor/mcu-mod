package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the first half of the fifth act: the assault on Wakanda, those who lead it, what the king says of it, and what it leaves. */
final class OutriderTexts {

	private OutriderTexts() {
	}

	static void write() {
		things();
		event();
		fights();
		king();
		dome();
	}

	private static void things() {
		add("entity.mcu.outrider", "Outrider", "Outrider");
		add("entity.mcu.cull_obsidian", "Cull Obsidian", "Cull Obsidian");
		add("entity.mcu.proxima", "Proxima Midnight", "Proxima Midnight");
		add("entity.mcu.needle_ship", "Needle Ship", "Vaisseau-aiguille");
		add("entity.mcu.chain_hammer", "Cull Obsidian's Hammer", "Marteau de Cull Obsidian");
		add("entity.mcu.thrown_proxima_spear", "Proxima's Spear", "Lance de Proxima");
		add("item.mcu.proxima_spear", "Proxima's Spear", "Lance de Proxima");
		add("tooltip.mcu.proxima_spear", "Use: throw it. It goes through everyone in its way and comes back to your hand", "Clic droit : la lancer. Elle traverse tous ceux qui sont sur sa route et revient dans votre main");
		McuTranslations.advancement("proxima_spear", "The Dome Holds", "Le dôme tient", "Obtain Proxima's spear", "Obtenez la lance de Proxima");
	}

	private static void event() {
		add("event.mcu.outriders", "Ships are falling on Wakanda", "Des vaisseaux tombent sur le Wakanda");
		add("event.mcu.outriders_wave", "Outriders - wave %s of %s", "Outriders - vague %s sur %s");
		add("event.mcu.outriders_dome", "Dome of the city", "Dôme de la cité");
		add("event.mcu.outriders_generator", "Generator of the dome", "Générateur du dôme");
		add("alert.mcu.outriders", "Wakanda is under attack", "Le Wakanda est attaqué");
		add("alert.mcu.outriders.text", "Go out by the gate and keep them off the dome", "Sortez par la porte et protégez le dôme");
		add("alert.mcu.outriders_weak", "The dome is weakening", "Le dôme faiblit");
		add("alert.mcu.outriders_weak.text", "Strike those who cling to it", "Frappez ceux qui s'y accrochent");
		add("alert.mcu.outriders_open", "The dome gives way", "Le dôme cède");
		add("alert.mcu.outriders_open.text", "In front of the gate: they are after the generator", "Devant la porte : ils en veulent au générateur");
		add("alert.mcu.outriders_last", "Two more are coming", "Deux autres arrivent");
		add("alert.mcu.outriders_last.text", "Beat Cull Obsidian and Proxima Midnight", "Battez Cull Obsidian et Proxima Midnight");
		add("alert.mcu.outriders_generator", "They are at the generator", "Ils sont au générateur");
		add("alert.mcu.outriders_generator.text", "If it goes out, the city is lost", "S'il s'éteint, la cité est perdue");
		add("alert.mcu.outriders_over", "Wakanda has held", "Le Wakanda a tenu");
		add("alert.mcu.outriders_over.text", "The ships leave, and the dome closes again", "Les vaisseaux repartent, et le dôme se referme");
		add("alert.mcu.outriders_lost", "The generator has gone out", "Le générateur s'est éteint");
		add("alert.mcu.outriders_lost.text", "Speak to T'Challa to try again", "Parlez à T'Challa pour recommencer");
		add("alert.mcu.outriders_raid", "A ship is falling", "Un vaisseau tombe");
		add("alert.mcu.outriders_raid.text", "Outriders, not far from you", "Des Outriders, pas loin de vous");
		add("message.mcu.outriders_nowhere", "There is no hidden city around here", "Il n'y a pas de cité cachée par ici");
		add("message.mcu.outriders_already", "It has already begun", "C'est déjà commencé");
		add("message.mcu.outriders_dome_down", "The dome of the city is down: its generator must be on first", "Le dôme de la cité est éteint : rallumez d'abord son générateur");
		add("message.mcu.outriders_peaceful", "In a peaceful world, nobody attacks Wakanda", "Dans un monde paisible, personne n'attaque le Wakanda");
		add("message.mcu.outriders_other", "Another attack is going on: wait for it to end", "Une autre attaque est en cours : attendez qu'elle se termine");
		add("message.mcu.outriders_none", "No Outrider is attacking", "Aucun Outrider n'attaque");
		add("message.mcu.outriders_started", "The Outriders are coming", "Les Outriders arrivent");
		add("message.mcu.outriders_stopped", "The Outriders are gone", "Les Outriders sont partis");
		add("message.mcu.outriders_spoils", "Proxima's spear is yours, and so is an amplifier for the generator of your own dome", "La lance de Proxima est à vous, ainsi qu'un amplificateur pour le générateur de votre dôme");
	}

	private static void fights() {
		add("alert.mcu.cull_obsidian_2", "Cull Obsidian is angry", "Cull Obsidian est furieux");
		add("alert.mcu.cull_obsidian_2.text", "When he strikes the ground, it shakes twice", "Quand il frappe le sol, le sol tremble deux fois");
		add("alert.mcu.cull_obsidian_3", "Cull Obsidian has fallen", "Cull Obsidian est tombé");
		add("alert.mcu.cull_obsidian_3.text", "Proxima Midnight is still there", "Il reste Proxima Midnight");
		add("alert.mcu.proxima_2", "Proxima Midnight is angry", "Proxima Midnight est furieuse");
		add("alert.mcu.proxima_2.text", "Her spear now shoots twice in a row", "Sa lance tire maintenant deux fois de suite");
		add("alert.mcu.proxima_3", "Proxima Midnight has fallen", "Proxima Midnight est tombée");
		add("alert.mcu.proxima_3.text", "Cull Obsidian is still there", "Il reste Cull Obsidian");
	}

	private static void king() {
		add("alert.mcu.tchalla_calls", "T'Challa is asking for you", "T'Challa vous demande");
		add("alert.mcu.tchalla_calls.text", "Go to the hidden city of Wakanda and speak to him", "Rendez-vous à la cité cachée du Wakanda et parlez-lui");
		add("speech.mcu.tchalla_calls.0", "You came quickly. Our lookouts have counted three ships above the plain, and they are not looking for a place to trade.",
				"Vous avez fait vite. Nos guetteurs ont compté trois vaisseaux au-dessus de la plaine, et ils ne cherchent pas un marché.");
		add("speech.mcu.tchalla_calls.1", "What they carry has no eyes and no fear. It will throw itself at the dome until the dome tires.",
				"Ce qu'ils transportent n'a ni yeux ni peur. Cela se jettera sur le dôme jusqu'à ce que le dôme se fatigue.");
		add("speech.mcu.tchalla_calls.2", "My guards will be at the gate, and I would like you beside them. Crouch and speak to me when you are ready: I will have the horns sounded.",
				"Mes gardes seront à la porte, et je vous voudrais à leurs côtés. Accroupissez-vous et parlez-moi quand vous serez prêt : je ferai sonner les cors.");
		add("message.mcu.tchalla_alarm", "T'Challa is waiting for your word: sneak and speak to him to have the alarm sounded", "T'Challa attend votre signal : parlez-lui accroupi pour qu'il fasse sonner l'alarme");
		add("message.mcu.tchalla_sure", "The alarm will bring the Outriders down on the city. Speak to T'Challa again, sneaking, if you are ready", "L'alarme attirera les Outriders sur la cité. Reparlez à T'Challa, accroupi, si vous êtes prêt");
	}

	private static void dome() {
		add("item.mcu.dome_amplifier", "Dome Amplifier", "Amplificateur de dôme");
		add("tooltip.mcu.dome_amplifier", "Use it on a personal dome generator: its dome takes half as much again before it falls", "À utiliser sur un générateur de dôme personnel : son dôme encaisse moitié plus avant de tomber");
		add("message.mcu.base_dome_amplified", "The amplifier is in place: the dome holds half as much again", "L'amplificateur est en place : le dôme tient moitié plus");
		add("screen.mcu.dome_no_amplifier", "No amplifier", "Pas d'amplificateur");
		add("screen.mcu.dome_take_amplifier", "Take out", "Retirer");
	}
}
