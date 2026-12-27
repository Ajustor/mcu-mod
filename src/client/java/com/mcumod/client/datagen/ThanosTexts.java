package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the fifth act, and of the fight that ends it on Titan. */
final class ThanosTexts {

	private ThanosTexts() {
	}

	static void write() {
		things();
		fight();
		act5();
	}

	private static void things() {
		add("entity.mcu.thanos", "Thanos", "Thanos");
		add("entity.mcu.soul_double", "Double of Thanos", "Double de Thanos");
		add("entity.mcu.falling_moon", "Piece of Moon", "Morceau de lune");
		add("entity.mcu.hurled_blade", "Thanos' Blade", "Lame de Thanos");
		add("entity.mcu.thrown_thanos_blade", "Thanos' Blade", "Lame de Thanos");
		add("item.mcu.thanos_blade", "Thanos' Double Blade", "Double lame de Thanos");
		add("tooltip.mcu.thanos_blade", "Use: a wide blow all around the front. Sneak and use: throw it, it comes back to your hand", "Clic droit : un large coup devant vous. Accroupi : la lancer, elle revient dans votre main");
		McuTranslations.item("thanos_helmet", "Thanos' Helmet", "Casque de Thanos");
		McuTranslations.item("thanos_chestplate", "Thanos' Chestplate", "Plastron de Thanos");
		McuTranslations.item("thanos_leggings", "Thanos' Leggings", "Jambières de Thanos");
		McuTranslations.item("thanos_boots", "Thanos' Boots", "Bottes de Thanos");
		add("suit.mcu.thanos", "Armour of Thanos", "Armure de Thanos");
		McuTranslations.advancement("thanos", "Not Today", "Pas aujourd'hui", "Beat Thanos on Titan and take his blade", "Battez Thanos sur Titan et prenez sa lame");
	}

	private static void fight() {
		add("alert.mcu.thanos", "Thanos", "Thanos");
		add("alert.mcu.thanos.text", "He has come home. Stay behind him when he swings, and step aside when he throws his blade", "Il est rentré chez lui. Restez dans son dos quand il frappe, et écartez-vous quand il lance sa lame");
		add("alert.mcu.thanos_2", "The gauntlet", "Le gant");
		add("alert.mcu.thanos_2.text", "Read the colour of his hand: jump over violet, leave the blue circle", "Lisez la couleur de sa main : sautez par-dessus le violet, quittez le cercle bleu");
		add("alert.mcu.thanos_3", "The moon is falling", "La lune tombe");
		add("alert.mcu.thanos_3.text", "Leave the circles. If he raises his fingers, strike him: three blows stop him", "Quittez les cercles. S'il lève les doigts, frappez-le : trois coups l'arrêtent");
		add("message.mcu.thanos_silent", "Nothing answers. Whoever is awaited here would only come for an Infinity Stone", "Rien ne répond. Celui qu'on attend ici ne viendrait que pour une pierre d'infinité");
		add("message.mcu.thanos_peaceful", "In a peaceful world, he stays away", "Dans un monde paisible, il ne vient pas");
		add("message.mcu.thanos_already", "He is already here", "Il est déjà là");
		add("message.mcu.thanos_elsewhere", "Only on Titan", "Seulement sur Titan");
		add("message.mcu.thanos_none", "Thanos is not here", "Thanos n'est pas là");
		add("message.mcu.thanos_started", "Thanos is coming", "Thanos arrive");
		add("message.mcu.thanos_stopped", "Thanos is gone", "Thanos est parti");
		add("message.mcu.thanos_spoils", "The blade and the armour of Thanos are yours. His stones went back to where he had borrowed them", "La lame et l'armure de Thanos sont à vous. Ses pierres sont retournées là où il les avait empruntées");
	}

	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.infinity." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What Fury says: when he asks for it, when it is under way, when it is done. */
	private static void fury(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.infinity." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void act5() {
		add("story.mcu.infinity", "Act 5: Infinity", "Acte 5 : L'infini");

		mission("wakanda", "Three Ships", "Trois vaisseaux",
				"Ships hang above the plain of Wakanda, and nobody knows who sent them. T'Challa is asking for you in the hidden city.",
				"Des vaisseaux flottent au-dessus de la plaine du Wakanda, et personne ne sait qui les envoie. T'Challa vous demande dans la cité cachée.",
				"Speak to T'Challa in the hidden city", "Parler à T'Challa dans la cité cachée");
		fury("wakanda", "T'Challa called me. Himself, on the telephone. That is how I know it is bad. Go and see him.",
				"T'Challa m'a appelé. En personne, au téléphone. C'est à ça que je sais que c'est grave. Allez le voir.",
				"He is in the hidden city. The guards know your face by now.", "Il est dans la cité cachée. Les gardes connaissent votre visage, maintenant.",
				"Outriders. A pretty name for something that has no face.", "Des Outriders. Un joli nom pour une chose qui n'a pas de visage.");

		mission("dome", "The Dome Must Hold", "Le dôme doit tenir",
				"The Outriders throw themselves at the dome by the dozen. Crouch and speak to T'Challa to have the alarm sounded, keep them off the dome, and beat the two who lead them.",
				"Les Outriders se jettent sur le dôme par dizaines. Parlez à T'Challa accroupi pour faire sonner l'alarme, protégez le dôme, et battez les deux qui les mènent.",
				"Hold until the ships leave", "Tenir jusqu'au départ des vaisseaux", "Defeat Outriders", "Vaincre des Outriders", "Defeat Cull Obsidian", "Vaincre Cull Obsidian", "Defeat Proxima Midnight", "Vaincre Proxima Midnight");
		fury("dome", "If that dome falls, everything under it is for the taking. Do not let it fall.",
				"Si ce dôme tombe, tout ce qu'il y a dessous est à prendre. Ne le laissez pas tomber.",
				"Hit the ones that cling to it. The two big ones come last.", "Frappez ceux qui s'y accrochent. Les deux gros viennent en dernier.",
				"Those two take orders from somebody. I would like to know where he lives.", "Ces deux-là prennent leurs ordres de quelqu'un. J'aimerais savoir où il habite.");

		mission("titan", "Where He Was Born", "Là où il est né",
				"The ships came from Titan, a world that died long ago. Only a ship of your own can take you there: fly out of the sky, and look for the rust-coloured planet.",
				"Les vaisseaux venaient de Titan, un monde mort depuis longtemps. Seul un vaisseau peut vous y mener : quittez le ciel, et cherchez la planète couleur de rouille.",
				"Set foot on Titan", "Poser le pied sur Titan");
		fury("titan", "We read the heading of those ships backwards. It ends on a dead world called Titan. I have no plane that goes there. You have something better.",
				"Nous avons lu la route de ces vaisseaux à l'envers. Elle finit sur un monde mort nommé Titan. Je n'ai pas d'avion qui y aille. Vous avez mieux.",
				"Take oxygen for the trip. Down there one can breathe, I am told.", "Prenez de l'oxygène pour le trajet. Sur place on respire, paraît-il.",
				"Empty, then. He will come if you bring him something he wants.", "Vide, donc. Il viendra si vous lui apportez quelque chose qu'il veut.");

		mission("thanos", "Thanos", "Thanos",
				"In the middle of the dead city lies a round square. Crouch and touch its ground, empty-handed, with an Infinity Stone on you, even inside the Tesseract or the gauntlet: he will know. He will not take it from you.",
				"Au milieu de la cité morte s'étend une place ronde. Accroupissez-vous et touchez-en le sol, mains vides, avec une pierre d'infinité sur vous, même rangée dans le Tesseract ou le gant : il le saura. Il ne vous la prendra pas.",
				"Call Thanos, and beat him", "Faire venir Thanos, et le vaincre");
		fury("thanos", "He thinks he saves worlds by halving them. Explain to him that we counted, and that nobody is spare. Do not go alone if you can help it.",
				"Il croit sauver les mondes en les coupant en deux. Expliquez-lui que nous avons compté, et que personne n'est en trop. N'y allez pas seul si vous pouvez l'éviter.",
				"Carry a stone and touch the ground of the square, crouching. Never let him finish that gesture with his fingers.", "Ayez une pierre sur vous et touchez le sol de la place, accroupi. Ne le laissez jamais finir son geste des doigts.",
				"Say that again. Slowly. I want to enjoy it.", "Répétez. Lentement. Je veux en profiter.");

		mission("rest", "A Quiet Morning", "Un matin tranquille",
				"It is over. Nick Fury would like to hear it from you.",
				"C'est fini. Nick Fury aimerait l'entendre de votre bouche.",
				"Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("rest", "Come back to the outpost. There is coffee. It is bad, but there is coffee.",
				"Revenez à l'avant-poste. Il y a du café. Il est mauvais, mais il y en a.",
				"The outpost. Coffee. Do not make me repeat it.", "L'avant-poste. Le café. Ne me faites pas répéter.",
				"I had a list of people to call when everything goes wrong. I am putting your name at the top. Now go home and sleep.", "J'avais une liste de gens à appeler quand tout va mal. Je mets votre nom en haut. Maintenant, rentrez dormir.");
	}
}
