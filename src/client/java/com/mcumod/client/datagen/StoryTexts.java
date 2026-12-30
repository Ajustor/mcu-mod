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
