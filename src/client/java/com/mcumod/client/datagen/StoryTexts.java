package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the story: the missions, what people say, and the screens around them. */
final class StoryTexts {

	private StoryTexts() {
	}

	static void write() {
		interfaceTexts();
		things();
		act1();
	}

	private static void interfaceTexts() {
		add("key.mcu.journal", "Mission Journal", "Journal des missions");
		add("screen.mcu.journal", "Mission journal", "Journal des missions");
		add("screen.mcu.journal_quiet", "Hide the reminder", "Masquer le rappel");
		add("screen.mcu.journal_remind", "Show the reminder", "Afficher le rappel");
		add("hud.mcu.story_count", "%s (%s/%s)", "%s (%s/%s)");
		add("hud.mcu.story_away", "%s blocks away", "À %s blocs");
		add("hud.mcu.story_at", "x %s, z %s", "x %s, z %s");
		add("hud.mcu.story_anywhere", "Wherever you like", "Où vous voulez");
		add("hud.mcu.story_unknown", "Not located: explore further", "Non localisé : explorez plus loin");
		add("hud.mcu.story_elsewhere", "In another world", "Dans un autre monde");
		add("message.mcu.story_restarted", "The story starts again", "L'histoire recommence");
		add("message.mcu.story_skipped", "%s mission(s) marked as done", "%s mission(s) marquée(s) comme accomplie(s)");
		add("message.mcu.fury_comes", "Nick Fury is on his way", "Nick Fury arrive");
		add("message.mcu.fury_here", "Nick Fury is already here", "Nick Fury est déjà là");
		add("message.mcu.fury_nowhere", "No room here for a visitor", "Pas de place ici pour un visiteur");
		add("message.mcu.transmitter_shield", "S.H.I.E.L.D. frequency: all quiet", "Fréquence du S.H.I.E.L.D. : rien à signaler");
		add("message.mcu.transmitter_off", "Transmitter off: no more reinforcements", "Émetteur coupé : plus de renforts");
		add("message.mcu.transmitter_silent", "This transmitter is already off", "Cet émetteur est déjà coupé");
		add("message.mcu.shield_agent.0", "The director is inside. Do not keep him waiting.", "Le directeur est à l'intérieur. Ne le faites pas attendre.");
		add("message.mcu.shield_agent.1", "HYDRA, here? I thought we had buried them.", "HYDRA, ici ? Je les croyais enterrés.");
		add("message.mcu.shield_agent.2", "Stay behind something when their heavies take aim.", "Mettez-vous à couvert quand leurs lourds visent.");
		add("message.mcu.shield_agent.3", "Their officers call for help. Hit them first.", "Leurs officiers appellent des renforts. Frappez-les d'abord.");
		camp();
		church();
	}

	/** Around Mjolnir. */
	private static void camp() {
		add("message.mcu.camp_agent.0", "It came down in the last storm. Nobody has moved it since.", "Il est tombé pendant le dernier orage. Personne ne l'a bougé depuis.");
		add("message.mcu.camp_agent.1", "Go on, try to lift it. Everybody does.", "Allez-y, essayez de le soulever. Tout le monde essaie.");
		add("message.mcu.camp_agent.2", "When a cloud gathers over the hole, look up. It is worth it.", "Quand un nuage se forme au-dessus du trou, levez les yeux. Cela vaut le coup.");
		add("message.mcu.camp_agent.3", "The site log is in the white tent, if you like reading.", "Le journal du site est dans la tente blanche, si vous aimez lire.");
		add("message.mcu.camp_agent.4", "You may look around. Just keep your hands off us.", "Vous pouvez faire le tour. Gardez seulement vos mains loin de nous.");
		add("book.mcu.camp_log", "Site Log", "Journal du site");
		add("book.mcu.camp_log.0", "SITE LOG\n\nDay 1.\nSomething fell from a clear sky last night. The hole is still warm, and the ground around it has turned to glass. The fence was up before dawn.",
				"JOURNAL DU SITE\n\nJour 1.\nQuelque chose est tombé d'un ciel sans nuage cette nuit. Le trou est encore chaud, et la terre autour s'est changée en verre. La clôture était debout avant l'aube.");
		add("book.mcu.camp_log.1", "Day 2.\nIt is a hammer. Eleven agents, one truck and one steel cable have tried to lift it. The cable gave first.\n\nWe are building over it, since we cannot take it away.",
				"Jour 2.\nC'est un marteau. Onze agents, un camion et un câble d'acier ont essayé de le soulever. Le câble a cédé en premier.\n\nNous construisons par-dessus, puisque nous ne pouvons pas l'emporter.");
		add("book.mcu.camp_log.2", "Day 4.\nNow and then a cloud gathers right above it, and nowhere else. Lightning strikes the hammer itself. Nothing burns, nobody is hurt.\n\nAs if somebody were calling it.",
				"Jour 4.\nDe temps en temps, un nuage se forme juste au-dessus, et nulle part ailleurs. La foudre frappe le marteau lui-même. Rien ne brûle, personne n'est blessé.\n\nComme si quelqu'un l'appelait.");
		add("book.mcu.camp_log.3", "Day 6.\nThe runes speak of whoever is worthy. New orders: let people in, let them try, be polite.\n\nShoot back only if you must.",
				"Jour 6.\nLes runes parlent de celui qui en est digne. Nouveaux ordres : laisser entrer les gens, les laisser essayer, rester polis.\n\nNe répondre que si l'on nous attaque.");
		add("book.mcu.camp_log.4", "Day 7.\nThe archives have found another file from the same shelf: a church, a tree carved in stone, and a blue light under the floor. 1942.\n\nOne thing at a time.",
				"Jour 7.\nLes archives ont trouvé un autre dossier sur la même étagère : une église, un arbre sculpté dans la pierre, et une lumière bleue sous le sol. 1942.\n\nChaque chose en son temps.");
	}

	/** Around the Tesseract. */
	private static void church() {
		add("entity.mcu.tonsberg_keeper", "Old Keeper", "Vieux gardien");
		add("message.mcu.keeper.0", "Good day to you. Mind the step, it is older than all the rest.", "Bien le bonjour. Attention à la marche, elle est plus vieille que tout le reste.");
		add("message.mcu.keeper.1", "My father kept this church, and his father before him. Nobody ever asks what there is to keep.", "Mon père gardait cette église, et son père avant lui. Personne ne demande jamais ce qu'il y a à garder.");
		add("message.mcu.keeper.2", "There is a stair in the west aisle. Go down and look at the tree of the world, it is a fine piece of work.", "Il y a un escalier dans le bas-côté ouest. Descendez voir l'arbre-monde, c'est un bel ouvrage.");
		add("message.mcu.keeper.3", "We used to polish the whole serpent, every spring. All but its eye: one does not touch its eye without a reason.", "Chaque printemps, nous polissions tout le serpent. Tout, sauf son œil : on ne touche pas à son œil sans raison.");
		add("message.mcu.keeper.4", "At night the floor of the choir turns blue. If you want to know why, put your hand on the eye of the serpent.", "La nuit, le sol du chœur devient bleu. Si vous voulez savoir pourquoi, posez la main sur l'œil du serpent.");
		add("book.mcu.parish", "Register of the Parish", "Registre de la paroisse");
		add("book.mcu.parish.0", "REGISTER OF THE PARISH OF TØNSBERG\n\nThe first keepers came by sea. They had with them a light that they did not want to leave in the open.",
				"REGISTRE DE LA PAROISSE DE TØNSBERG\n\nLes premiers gardiens vinrent par la mer. Ils portaient une lumière qu'ils ne voulaient pas laisser au grand jour.");
		add("book.mcu.parish.1", "They dug under the choir. On the north wall of the crypt they carved the tree of the world, and the serpent that holds it. Behind the tree, they put the light.",
				"Ils creusèrent sous le chœur. Sur le mur nord de la crypte, ils sculptèrent l'arbre-monde, et le serpent qui l'entoure. Derrière l'arbre, ils mirent la lumière.");
		add("book.mcu.parish.2", "March 1942.\nThey came with machines, and asked where it was. We showed them the tomb. They broke what they could, and never looked at the wall.",
				"Mars 1942.\nIls sont venus avec des machines, et ont demandé où elle était. Nous leur avons montré le tombeau. Ils ont cassé ce qu'ils ont pu, sans jamais regarder le mur.");
		add("book.mcu.parish.3", "To whoever keeps this church after me.\n\nTouch the eye of the serpent. The tree opens. Touch it again, and it closes.\n\nNever tell anybody who does not ask.",
				"À qui gardera cette église après moi.\n\nTouchez l'œil du serpent. L'arbre s'ouvre. Touchez-le encore, et il se referme.\n\nN'en parlez jamais à qui ne demande rien.");
		add("sign.mcu.serpent.0", "The serpent", "Le serpent");
		add("sign.mcu.serpent.1", "opens to those", "s'ouvre à qui");
		add("sign.mcu.serpent.2", "who touch", "touche");
		add("sign.mcu.serpent.3", "its eye", "son œil");
	}

	private static void things() {
		add("item.mcu.fury_pager", "Fury's Pager", "Bipeur de Fury");
		add("tooltip.mcu.fury_pager", "Use: Nick Fury comes to you, wherever you are", "Clic droit : Nick Fury vous rejoint, où que vous soyez");
		add("item.mcu.tesseract_cell", "Tesseract Cell", "Cellule du Tesseract");
		add("tooltip.mcu.tesseract_cell", "Mends HYDRA and S.H.I.E.L.D. guns at an anvil", "Répare les armes d'HYDRA et du S.H.I.E.L.D. à l'enclume");
		add("tooltip.mcu.energy_weapon", "Use: fire", "Clic droit : tirer");
		add("item.mcu.hydra_rifle", "HYDRA Rifle", "Fusil d'HYDRA");
		add("item.mcu.hydra_cannon", "HYDRA Cannon", "Canon d'HYDRA");
		add("item.mcu.hydra_pistol", "HYDRA Pistol", "Pistolet d'HYDRA");
		add("item.mcu.shield_pistol", "S.H.I.E.L.D. Pistol", "Pistolet du S.H.I.E.L.D.");
		add("item.mcu.red_skull_pistol", "Red Skull's Pistol", "Pistolet de Crâne Rouge");
		add("block.mcu.transmitter", "Transmitter", "Émetteur");
		add("entity.mcu.hydra_rifleman", "HYDRA Rifleman", "Fusilier d'HYDRA");
		add("entity.mcu.hydra_heavy", "HYDRA Heavy", "Lourd d'HYDRA");
		add("entity.mcu.hydra_officer", "HYDRA Officer", "Officier d'HYDRA");
		add("entity.mcu.red_skull", "Red Skull", "Crâne Rouge");
		add("entity.mcu.shield_agent", "S.H.I.E.L.D. Agent", "Agent du S.H.I.E.L.D.");
		add("entity.mcu.shield_senior_agent", "Senior Agent", "Agent chevronné");
		add("entity.mcu.nick_fury", "Nick Fury", "Nick Fury");
		add("entity.mcu.energy_bolt", "Energy Bolt", "Décharge d'énergie");
		add("alert.mcu.red_skull", "The Red Skull", "Crâne Rouge");
		add("alert.mcu.red_skull.text", "The master of the fortress rises from his throne", "Le maître de la forteresse se lève de son trône");
		add("alert.mcu.red_skull_2", "The Tesseract answers him", "Le Tesseract lui répond");
		add("alert.mcu.red_skull_2.text", "Put a pillar between you and its ray", "Mettez un pilier entre son rayon et vous");
		add("alert.mcu.red_skull_3", "The fortress has fallen", "La forteresse est tombée");
		add("alert.mcu.red_skull_3.text", "HYDRA has lost its head", "HYDRA a perdu sa tête");
		McuTranslations.advancement("fury_pager", "Bigger Universe", "Un plus vaste univers", "Carry Nick Fury's pager", "Portez le bipeur de Nick Fury");
		McuTranslations.advancement("red_skull", "Cut Off One Head", "Une tête de moins", "Take the Red Skull's pistol from him", "Prenez son pistolet à Crâne Rouge");
	}

	/** @param goals English then French, one pair after the other */
	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.hydra." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What Fury says: when he asks for it, when it is under way, when it is done. */
	private static void fury(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.hydra." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void act1() {
		add("story.mcu.says", ": ", " : ");
		add("story.mcu.hydra", "Act 1: HYDRA", "Acte 1 : HYDRA");
		add("story.mcu.nick_fury.idle.0", "Nothing for you today. Enjoy it, it never lasts.", "Rien pour vous aujourd'hui. Profitez-en, ça ne dure jamais.");
		add("story.mcu.nick_fury.idle.1", "Keep the pager. The next time will be worse.", "Gardez le bipeur. La prochaine fois sera pire.");
		add("story.mcu.nick_fury.idle.2", "I still have one good eye, and it is on you.", "Il me reste un bon œil, et il est sur vous.");

		mission("contact", "First Contact", "Premier contact",
				"S.H.I.E.L.D. has set up outposts all over the country. Its director would like a word with people like you.",
				"Le S.H.I.E.L.D. a installé des avant-postes un peu partout. Son directeur aimerait parler aux gens comme vous.",
				"Reach a S.H.I.E.L.D. outpost", "Rejoindre un avant-poste du S.H.I.E.L.D.", "Talk to Nick Fury", "Parler à Nick Fury");
		fury("contact", "You found us. Good, that was the first test.", "Vous nous avez trouvés. Bien, c'était le premier test.",
				"You found us. Good, that was the first test.", "Vous nous avez trouvés. Bien, c'était le premier test.",
				"Nick Fury, director of S.H.I.E.L.D. You think you are the only one with a gift? Take this pager: press it, and I come.",
				"Nick Fury, directeur du S.H.I.E.L.D. Vous vous croyez seul à avoir un don ? Prenez ce bipeur : appuyez, et j'arrive.");

		mission("signal", "The Signal", "Le signal",
				"A radio mast sends orders in a code nobody has used since the war. Find who is on the other end and silence them.",
				"Une antenne émet des ordres dans un code que personne n'utilise plus depuis la guerre. Trouvez qui parle, et faites-les taire.",
				"Find the HYDRA outpost", "Trouver l'avant-poste d'HYDRA", "Defeat HYDRA soldiers", "Vaincre des soldats d'HYDRA",
				"Turn off their transmitter", "Couper leur émetteur", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("signal", "We are picking up a signal, in an old HYDRA code. Follow the mast, deal with the soldiers, cut the transmitter.",
				"Nous captons un signal, dans un vieux code d'HYDRA. Repérez l'antenne, réglez le compte des soldats, coupez l'émetteur.",
				"That signal is still on the air. Their officers call for help: cut the transmitter and nobody will answer.",
				"Ce signal émet toujours. Leurs officiers appellent des renforts : coupez l'émetteur et personne ne répondra.",
				"So it is true: HYDRA never died. And the blue light in their guns is the Tesseract's.",
				"C'est donc vrai : HYDRA n'est jamais morte. Et la lumière bleue de leurs armes est celle du Tesseract.");

		mission("scepter", "The Scepter", "Le sceptre",
				"Under a blockhouse lost in the woods, HYDRA studies a weapon that is not from this world.",
				"Sous un blockhaus perdu dans les bois, HYDRA étudie une arme qui ne vient pas de ce monde.",
				"Find the HYDRA base in the woods", "Trouver la base d'HYDRA dans les bois", "Take Loki's scepter", "Prendre le sceptre de Loki", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("scepter", "Your outpost was taking orders from a base in the woods. They keep a scepter there. Bring it back. Do not look at it too long.",
				"Votre avant-poste recevait ses ordres d'une base dans les bois. Ils y gardent un sceptre. Rapportez-le. Ne le regardez pas trop longtemps.",
				"The scepter is under the blockhouse. Look for the ladder.", "Le sceptre est sous le blockhaus. Cherchez l'échelle.",
				"Keep it: it is safer with you than in one of our vaults. Its owner will want it back, some day.",
				"Gardez-le : il est plus en sûreté avec vous que dans nos coffres. Son propriétaire voudra le reprendre, un jour.");

		mission("laboratory", "The Laboratory", "Le laboratoire",
				"The guns come from somewhere. A shed that hides a shaft, says the scepter's paperwork.",
				"Ces armes viennent bien de quelque part. D'une cabane qui cache un puits, disent les papiers trouvés avec le sceptre.",
				"Find the underground laboratory", "Trouver le laboratoire souterrain", "Defeat HYDRA heavies", "Vaincre des lourds d'HYDRA",
				"Turn off the terminal at the back", "Couper le terminal du fond", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("laboratory", "They fill their guns in a laboratory, underground. Heavies guard it: when their cannon lights up, do not stay in front.",
				"Ils chargent leurs armes dans un laboratoire, sous terre. Des lourds le gardent : quand leur canon s'illumine, ne restez pas devant.",
				"Look for a stone shed with nothing around it. The terminal is under the emblem.", "Cherchez une cabane de pierre isolée. Le terminal est sous l'emblème.",
				"We read their files. One name on every order: Johann Schmidt. He should have died in 1945.",
				"Nous avons lu leurs dossiers. Un seul nom sur tous les ordres : Johann Schmidt. Il aurait dû mourir en 1945.");

		mission("fortress", "The Red Skull", "Crâne Rouge",
				"Johann Schmidt waits in his fortress, with the Tesseract. Cut off the head: we shall see about the others.",
				"Johann Schmidt attend dans sa forteresse, avec le Tesseract. Coupez cette tête : nous verrons pour les autres.",
				"Find the fortress", "Trouver la forteresse", "Defeat the Red Skull", "Vaincre Crâne Rouge", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("fortress", "The stairs are in the south-west corner of the yard. He shows what he is about to do: leave the marks on the ground, put a pillar between you and the ray.",
				"L'escalier est dans l'angle sud-ouest de la cour. Il annonce ses coups : quittez les marques au sol, mettez un pilier entre le rayon et vous.",
				"Schmidt is still breathing. Bring a shield, bring friends, bring both.", "Schmidt respire encore. Prenez un bouclier, des amis, ou les deux.",
				"It is over for HYDRA. For today. But someone else has felt the Tesseract wake up, and he is not from around here. Rest. I will call.",
				"C'en est fini d'HYDRA. Pour aujourd'hui. Mais quelqu'un d'autre a senti le Tesseract se réveiller, et il n'est pas d'ici. Reposez-vous. J'appellerai.");
	}
}
