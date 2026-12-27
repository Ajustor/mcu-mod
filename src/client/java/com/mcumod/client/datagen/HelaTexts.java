package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the first half of the fourth act: Ragnarok, the dead, Fenris, Hela, and what Heimdall says of it. */
final class HelaTexts {

	private HelaTexts() {
	}

	static void write() {
		things();
		event();
		fights();
		heimdall();
	}

	private static void things() {
		add("entity.mcu.hela", "Hela", "Hela");
		add("entity.mcu.fenris", "Fenris", "Fenris");
		add("entity.mcu.dead_warrior", "Dead Warrior", "Guerrier mort");
		add("entity.mcu.dead_archer", "Dead Archer", "Archer mort");
		add("entity.mcu.ground_blade", "Hela's Blades", "Lames de Hela");
		add("entity.mcu.thrown_blade", "Hela's Blade", "Lame de Hela");
		add("entity.mcu.dead_arrow", "Dead Man's Arrow", "Flèche de mort");
		add("item.mcu.necrosword", "Necrosword", "Nécro-épée");
		add("tooltip.mcu.necrosword", "Use: throw a fan of blades. Sneak and use: raise a line of them out of the ground", "Clic droit : lance des lames en éventail. Accroupi : en fait sortir une rangée du sol");
		add("item.mcu.hela_helmet", "Hela's Headdress", "Coiffe de Hela");
		add("tooltip.mcu.hela_helmet", "Worn, on the head or in the hero equipment: the Necrosword gives more blades, and the dead leave you alone until you strike them",
				"Portée sur la tête ou dans l'équipement de héros : la Nécro-épée donne plus de lames, et les morts vous laissent tranquille tant que vous ne les frappez pas");
		McuTranslations.advancement("hela", "Kneel", "À genoux", "Obtain Hela's headdress", "Obtenez la coiffe de Hela");
		McuTranslations.advancement("necrosword", "Made of Night", "Forgée dans la nuit", "Obtain the Necrosword", "Obtenez la Nécro-épée");
	}

	private static void event() {
		add("event.mcu.ragnarok", "Ragnarök", "Ragnarök");
		add("event.mcu.ragnarok_wave", "The dead of Asgard - wave %s of %s", "Les morts d'Asgard - vague %s sur %s");
		add("event.mcu.ragnarok_throne", "Hela is waiting in the palace", "Hela attend au palais");
		add("event.mcu.observatory", "Observatory", "Observatoire");
		add("alert.mcu.ragnarok", "Ragnarök", "Ragnarök");
		add("alert.mcu.ragnarok.text", "The dead rise on the bridge. Keep them from the observatory", "Les morts se lèvent sur le pont. Ne les laissez pas atteindre l'observatoire");
		add("alert.mcu.ragnarok_again", "The sky is red again", "Le ciel est rouge à nouveau");
		add("alert.mcu.ragnarok_again.text", "The bridge holds this time. Hela is waiting in the palace", "Cette fois le pont tient. Hela attend au palais");
		add("alert.mcu.ragnarok_last", "Last wave", "Dernière vague");
		add("alert.mcu.ragnarok_last.text", "Something heavier is coming with them", "Quelque chose de plus lourd vient avec eux");
		add("alert.mcu.ragnarok_gate", "The observatory is giving way", "L'observatoire cède");
		add("alert.mcu.ragnarok_gate.text", "Strike those who are at its door", "Frappez ceux qui sont à sa porte");
		add("alert.mcu.ragnarok_lost", "The observatory has fallen silent", "L'observatoire s'est tu");
		add("alert.mcu.ragnarok_lost.text", "The dead are gone, for now. Ask Heimdall for his horn again", "Les morts sont repartis, pour l'instant. Redemandez son cor à Heimdall");
		add("alert.mcu.ragnarok_held", "The bridge has held", "Le pont a tenu");
		add("alert.mcu.ragnarok_held.text", "The sky turns red: Hela is waiting in the palace, at the other end of the bridge", "Le ciel vire au rouge : Hela attend au palais, à l'autre bout du pont");
		add("alert.mcu.ragnarok_over", "Hela is beaten", "Hela est vaincue");
		add("alert.mcu.ragnarok_over.text", "The dead lie down again, and the sky clears", "Les morts se recouchent, et le ciel s'éclaircit");
		add("message.mcu.ragnarok_already", "It has already begun", "C'est déjà commencé");
		add("message.mcu.ragnarok_peaceful", "In a peaceful world, the dead sleep", "Dans un monde paisible, les morts dorment");
		add("message.mcu.ragnarok_elsewhere", "Only in Asgard", "Seulement à Asgard");
		add("message.mcu.ragnarok_none", "There is no Ragnarök going on", "Aucun Ragnarök en cours");
		add("message.mcu.ragnarok_started", "Ragnarök begins in Asgard", "Le Ragnarök commence à Asgard");
		add("message.mcu.ragnarok_stopped", "Ragnarök is over", "Le Ragnarök est terminé");
	}

	private static void fights() {
		add("alert.mcu.fenris", "Fenris", "Fenris");
		add("alert.mcu.fenris.text", "Step out of his way when he scrapes the ground: he runs straight ahead", "Écartez-vous quand il gratte le sol : il court droit devant lui");
		add("alert.mcu.fenris_2", "Fenris is angry", "Fenris est furieux");
		add("alert.mcu.fenris_2.text", "His howl raises more of the dead", "Son hurlement relève d'autres morts");
		add("alert.mcu.fenris_3", "Fenris is down", "Fenris est à terre");
		add("alert.mcu.fenris_3.text", "Finish off the dead", "Achevez les morts");
		add("alert.mcu.hela", "Hela", "Hela");
		add("alert.mcu.hela.text", "Leave the green cracks. What you throw at her face, she catches", "Quittez les fissures vertes. Ce que vous lui lancez au visage, elle l'attrape");
		add("alert.mcu.hela_2", "The goddess of death", "La déesse de la mort");
		add("alert.mcu.hela_2.text", "Her blades form walls: each has one way through", "Ses lames forment des murs : chacun a un passage");
		add("alert.mcu.inner_storm", "The lightning is yours", "La foudre est à vous");
		add("alert.mcu.inner_storm.text", "It strikes with every one of your blows, hammer or not", "Elle frappe à chacun de vos coups, avec ou sans marteau");
		add("message.mcu.hela_catches", "Hela caught %s: it will come back to you in a few seconds", "Hela a attrapé %s : vous la récupérerez dans quelques secondes");
		add("message.mcu.hela_no_room", "%s is waiting for a free place in your inventory", "%s attend une place libre dans votre inventaire");
		add("message.mcu.hela_spoils", "The Necrosword and the headdress of Hela are yours", "La Nécro-épée et la coiffe de Hela sont à vous");
	}

	private static void heimdall() {
		add("alert.mcu.heimdall_calls", "Heimdall is calling you", "Heimdall vous appelle");
		add("alert.mcu.heimdall_calls.text", "Under the open sky, sneak and look up: he will take you to Asgard", "À ciel ouvert, accroupissez-vous et regardez en l'air : il vous emmènera à Asgard");
		add("message.mcu.heimdall_calls", "Heimdall is calling you to Asgard. Under the open sky, sneak and look straight up for a few seconds.",
				"Heimdall vous appelle à Asgard. À ciel ouvert, accroupissez-vous et regardez droit vers le ciel quelques secondes.");
		add("message.mcu.heimdall_sees", "Heimdall sees you: do not move", "Heimdall vous voit : ne bougez plus");
		add("speech.mcu.heimdall_ragnarok", "You came. Hela is back, Odin's first child, and the dead rise wherever she walks. They will march on this observatory, for the bridge that leads to every world. Sneak and speak to me when you are ready: I will sound the horn.",
				"Vous êtes venu. Hela est revenue, l'aînée d'Odin, et les morts se lèvent partout où elle marche. Ils viendront prendre cet observatoire, pour le pont qui mène à tous les mondes. Accroupissez-vous et parlez-moi quand vous serez prêt : je sonnerai le cor.");
		add("message.mcu.heimdall_horn", "Heimdall keeps his horn ready against Hela: sneak and speak to him to have it sounded", "Heimdall garde son cor prêt contre Hela : parlez-lui accroupi pour qu'il le sonne");
		add("message.mcu.heimdall_sure", "The horn will bring Hela and her dead to Asgard. Speak to Heimdall again, sneaking, if you are ready", "Le cor fera venir Hela et ses morts à Asgard. Reparlez à Heimdall, accroupi, si vous êtes prêt");
	}
}
