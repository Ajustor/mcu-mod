package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the third act: Ultron, his drones, the factory and Sokovia. */
final class UltronTexts {

	private UltronTexts() {
	}

	static void write() {
		things();
		event();
		master();
		messages();
		logs();
		act3();
	}

	private static void things() {
		add("entity.mcu.ultron", "Ultron", "Ultron");
		add("entity.mcu.ultron_sentinel", "Ultron Sentinel", "Sentinelle d'Ultron");
		add("entity.mcu.ultron_striker", "Ultron Striker", "Assaillant d'Ultron");
		add("entity.mcu.ultron_carrier", "Ultron Carrier", "Porteur d'Ultron");
		add("entity.mcu.ultron_debris", "Rubble", "Gravats");
		add("block.mcu.sokovia_core", "Core of Sokovia", "Noyau de Sokovie");
		add("block.mcu.drone_assembler", "Drone Assembler", "Assembleur de drones");
		add("block.mcu.drone_shell", "Drone Shell", "Carcasse de drone");
		add("item.mcu.ultron_core", "Ultron's Core", "Noyau d'Ultron");
		add("tooltip.mcu.ultron_core", "Use once: from then on, the suit you wear mends itself. One of nanites mends faster in its housing instead", "Clic droit, une fois : votre armure portée se répare ensuite toute seule. En nanites, elle se répare plutôt plus vite dans son boîtier");
		add("message.mcu.ultron_core_used", "Your suits have learned to mend themselves", "Vos armures savent désormais se réparer seules");
		add("message.mcu.ultron_core_known", "Your suits already mend themselves", "Vos armures se réparent déjà seules");
		McuTranslations.advancement("ultron", "No Strings", "Sans fils", "Obtain Ultron's core", "Obtenez le noyau d'Ultron");
	}

	private static void event() {
		add("event.mcu.uprising", "Sokovia rises", "La Sokovie s'élève");
		add("event.mcu.uprising_wave", "Ultron's drones - wave %s of %s", "Drones d'Ultron - vague %s sur %s");
		add("event.mcu.core", "Core", "Noyau");
		add("alert.mcu.uprising", "The core is waking up", "Le noyau s'éveille");
		add("alert.mcu.uprising.text", "Stay close to it: the drones will come for it", "Restez à côté : les drones viendront pour lui");
		add("alert.mcu.uprising.far", "%s blocks away, to the %s. Hold it against the drones", "À %s blocs, vers %s. Défendez-le contre les drones");
		add("alert.mcu.uprising_quake", "The ground is leaving", "Le sol s'en va");
		add("alert.mcu.uprising_quake.text", "They come from every side", "Ils arrivent de tous les côtés");
		add("alert.mcu.uprising_last", "Last wave", "Dernière vague");
		add("alert.mcu.uprising_last.text", "Stay away from the red circles", "Écartez-vous des cercles rouges");
		add("alert.mcu.uprising_core", "The core is giving way", "Le noyau cède");
		add("alert.mcu.uprising_core.text", "Strike those who are at it", "Frappez ceux qui s'y attaquent");
		add("alert.mcu.uprising_lost", "The core has stopped", "Le noyau s'est arrêté");
		add("alert.mcu.uprising_lost.text", "The town is still there. Touch the core to try again", "La ville tient toujours. Touchez le noyau pour recommencer");
		add("alert.mcu.uprising_over", "The drones are down", "Les drones sont à terre");
		add("alert.mcu.uprising_over.text", "The core left something behind", "Le noyau a laissé quelque chose");
	}

	private static void master() {
		add("alert.mcu.ultron", "Ultron", "Ultron");
		add("alert.mcu.ultron.text", "He comes down on the square. Jump over his ray", "Il descend sur la place. Sautez par-dessus son rayon");
		add("alert.mcu.ultron_2", "His body is empty", "Son corps est vide");
		add("alert.mcu.ultron_2.text", "His mind fled into the glowing drone. Shoot it down", "Son esprit a fui dans le drone qui brille. Abattez-le");
		add("alert.mcu.ultron_caught", "He had to hurry", "Il a dû se presser");
		add("alert.mcu.ultron_caught.text", "A body of vibranium, but a weakened one", "Un corps de vibranium, mais affaibli");
		add("alert.mcu.ultron_back", "He found a better body", "Il a trouvé un meilleur corps");
		add("alert.mcu.ultron_back.text", "Vibranium. His ray now comes back the other way", "Du vibranium. Son rayon repasse dans l'autre sens");
		add("message.mcu.ultron_left", "Ultron has left. He will be back as soon as you return to the square", "Ultron est parti. Il reviendra dès que vous serez de retour sur la place");
		add("alert.mcu.ultron_3", "Ultron is beaten", "Ultron est vaincu");
		add("alert.mcu.ultron_3.text", "Every one of him", "Jusqu'au dernier");
	}

	private static void messages() {
		add("message.mcu.drone_clings", "It holds on to you: strike it, or sneak to shake it off", "Il s'accroche à vous : frappez-le, ou accroupissez-vous pour le décrocher");
		add("message.mcu.core_already", "It has already begun", "C'est déjà commencé");
		add("message.mcu.core_peaceful", "Nothing answers in a peaceful world", "Rien ne répond dans un monde paisible");
		add("message.mcu.portal_uprising", "Not while a core is awake: Ultron's drones come first", "Pas tant qu'un noyau est éveillé : d'abord les drones d'Ultron");
		add("message.mcu.core_invasion", "Not while the sky is open: close the portal first", "Pas tant que le ciel est ouvert : fermez d'abord le portail");
		add("message.mcu.core_asleep", "It hums under your hand, and does not know you", "Il vibre sous votre main, et ne vous connaît pas");
		add("message.mcu.core_over", "It is silent. Leave it that way", "Il s'est tu. Laissez-le ainsi");
		add("message.mcu.core_sure", "Touching it will bring Ultron here. Touch it again if you are ready", "Y toucher fera venir Ultron. Touchez encore si vous êtes prêt");
		add("message.mcu.core_starts", "The core answers", "Le noyau répond");
		add("message.mcu.assembler_off", "The assembler stops. Nothing more will come out of it", "L'assembleur s'arrête. Plus rien n'en sortira");
		add("message.mcu.assembler_silent", "The assembler has already been stopped", "L'assembleur est déjà arrêté");
	}

	private static void log(String place, String en, String fr, String... entries) {
		String key = "log.mcu." + place;
		add(key, en, fr);
		for (int i = 0; i < entries.length; i += 4) {
			String one = key + "." + (i / 4 + 1);
			add(one + ".when", entries[i], entries[i + 1]);
			add(one, entries[i + 2], entries[i + 3]);
		}
	}

	private static void logs() {
		log("drone_factory", "Terminal - Assembly line", "Terminal - Chaîne de montage",
				"Order 1", "Ordre 1", "Build one body. It is for me. The first one was made of what I found on the floor.", "Construire un corps. Il est pour moi. Le premier était fait de ce qui traînait par terre.",
				"Order 17", "Ordre 17", "Build more. When one of them falls I am still in the others. People only have the one, and they are so careless with it.",
				"En construire d'autres. Quand l'un tombe, je suis encore dans les autres. Les gens n'en ont qu'un, et ils en prennent si peu soin.",
				"Order 212", "Ordre 212", "Vibranium received from the coast. Keep it for the last body, the good one.", "Vibranium reçu de la côte. Le garder pour le dernier corps, le bon.",
				"Order 340", "Ordre 340", "Sokovia: the core is in place under the church. Lift the town, then let it go. Nobody asks what a church is standing on.",
				"Sokovie : le noyau est en place sous l'église. Soulever la ville, puis la lâcher. Personne ne demande sur quoi repose une église.");
		log("sokovia", "Radio of the town hall", "Radio de la mairie",
				"Monday", "Lundi", "The bells rang on their own. The priest says it is the wind. There was no wind.", "Les cloches ont sonné toutes seules. Le prêtre dit que c'est le vent. Il n'y avait pas de vent.",
				"Tuesday", "Mardi", "Metal men are digging in the church. They were polite. They asked us to stay at home.", "Des hommes de métal creusent dans l'église. Ils ont été polis. Ils nous ont demandé de rester chez nous.",
				"Wednesday", "Mercredi", "The glasses walk across the tables. We are leaving by the north road, all of us, the cats too.", "Les verres se promènent sur les tables. Nous partons par la route du nord, tous, les chats aussi.",
				"Thursday", "Jeudi", "To whoever comes: that thing answers when it is touched. If you wake it, do not let them reach it.", "À qui viendra : cette chose répond quand on la touche. Si vous la réveillez, ne les laissez pas l'atteindre.");
	}

	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.ultron." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What Fury says: when he asks for it, when it is under way, when it is done. */
	private static void fury(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.ultron." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void act3() {
		add("story.mcu.ultron", "Act 3: Ultron", "Acte 3 : Ultron");

		mission("wakanda", "Wakanda", "Le Wakanda",
				"Somebody is stealing vibranium, and only one country has any. Its king may know who.",
				"Quelqu'un vole du vibranium, et un seul pays en possède. Son roi sait peut-être qui.",
				"Find the city of Wakanda", "Trouver la cité du Wakanda", "Speak to King T'Challa", "Parler au roi T'Challa");
		fury("wakanda", "Machines with Stark's design and nobody's manners are stealing vibranium. There is one country that sells none. Go and ask its king, and mind your tone.",
				"Des machines au dessin de Stark et aux manières de personne volent du vibranium. Un pays n'en vend pas. Allez voir son roi, et soignez le ton.",
				"Wakanda does not appear on maps. It is on yours now. Ask for T'Challa.", "Le Wakanda ne figure sur aucune carte. Il est sur la vôtre, maintenant. Demandez T'Challa.",
				"So the king talked to you. That is more than he does with me.", "Le roi vous a donc parlé. C'est plus qu'il n'en fait avec moi.");

		mission("factory", "The Factory", "L'usine",
				"The stolen vibranium went to an old depot. Under it, a machine builds bodies day and night for something called Ultron.",
				"Le vibranium volé est parti vers un vieux dépôt. Dessous, une machine fabrique des corps jour et nuit pour un certain Ultron.",
				"Find the drone factory", "Trouver l'usine de drones", "Read the terminal", "Lire le terminal",
				"Stop the assembler", "Arrêter l'assembleur", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("factory", "The trail ends at a depot nobody has rented in ten years. The stairs are in the shed. Read what there is to read, then switch that line off.",
				"La piste s'arrête à un dépôt que personne ne loue depuis dix ans. L'escalier est dans le hangar. Lisez ce qu'il y a à lire, puis arrêtez cette chaîne.",
				"The terminal and the assembler are at the north end of the hall. As long as it runs, it makes more of them.",
				"Le terminal et l'assembleur sont au nord de la salle. Tant qu'il tourne, il en fabrique d'autres.",
				"Ultron. A peace programme that read the news. And now he has a town.", "Ultron. Un programme de paix qui a lu les journaux. Et maintenant, il a une ville.");

		mission("sokovia", "Sokovia", "La Sokovie",
				"Ultron has put an engine under a church, to lift a whole town and drop it. Wake it, hold it against his drones, and he will come himself.",
				"Ultron a mis un moteur sous une église, pour soulever une ville et la lâcher. Réveillez-le, défendez-le contre ses drones, et il viendra lui-même.",
				"Find the church of Sokovia", "Trouver l'église de Sokovie", "Destroy Ultron's drones", "Détruire des drones d'Ultron",
				"Touch the core, then hold", "Toucher le noyau, puis tenir", "Defeat Ultron", "Vaincre Ultron", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("sokovia", "The people are out. The engine is in the church, where the altar was. Touch it and he will send everything he has. Let him: I want it all in one place.",
				"Les habitants sont partis. Le moteur est dans l'église, à la place de l'autel. Touchez-le, il enverra tout ce qu'il a. Tant mieux : je veux tout au même endroit.",
				"If the core stops, touch it again. When his body goes limp, he is in the drone that glows: shoot that one.",
				"Si le noyau s'arrête, touchez-le de nouveau. Quand son corps se vide, il est dans le drone qui brille : abattez celui-là.",
				"No more Ultron. Stark will want to know what he did wrong. I have a list. Keep that core, your suits can learn from it.",
				"Plus d'Ultron. Stark voudra savoir ce qu'il a raté. J'ai une liste. Gardez ce noyau, vos armures ont des choses à y apprendre.");
	}
}
