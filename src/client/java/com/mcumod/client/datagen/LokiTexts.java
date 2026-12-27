package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of the second act: Loki, his places and what one takes from him. */
final class LokiTexts {

	private LokiTexts() {
	}

	static void write() {
		things();
		messages();
		log();
		act2();
	}

	private static void things() {
		add("entity.mcu.loki", "Loki", "Loki");
		add("entity.mcu.loki_double", "Loki", "Loki");
		add("entity.mcu.loki_dagger", "Loki's Dagger", "Dague de Loki");
		add("entity.mcu.enthralled_agent", "Enthralled Agent", "Agent envoûté");
		add("item.mcu.loki_helmet", "Loki's Helmet", "Casque de Loki");
		add("item.mcu.loki_dagger", "Loki's Dagger", "Dague de Loki");
		add("tooltip.mcu.loki_dagger", "Use: throw its image, the dagger stays in your hand", "Clic droit : lance son image, la dague reste en main");
		McuTranslations.skill("illusion", "Illusion", "Illusion", "Leaves a double of you that draws your enemies until the first blow, and hides you for five seconds. Striking or being hit gives you away",
				"Laisse un double qui attire vos ennemis jusqu'au premier coup, et vous cache cinq secondes. Frapper ou être touché vous trahit");
		add("alert.mcu.loki", "Loki", "Loki");
		add("alert.mcu.loki.text", "One of him, for now", "Un seul, pour l'instant");
		add("alert.mcu.loki_2", "Loki stops playing", "Loki cesse de jouer");
		add("alert.mcu.loki_2.text", "When the scepter rises, get behind a pillar", "Quand le sceptre se lève, passez derrière un pilier");
		add("alert.mcu.loki_3", "Loki is beaten", "Loki est vaincu");
		add("alert.mcu.loki_3.text", "He is smiling. Look at the machine", "Il sourit. Regardez la machine");
		McuTranslations.advancement("loki", "Which One?", "Lequel ?", "Obtain Loki's helmet", "Obtenez le casque de Loki");
	}

	private static void messages() {
		add("message.mcu.loki_sway", "The scepter wants your mind: out of his sight!", "Le sceptre cherche votre esprit : hors de sa vue !");
		add("message.mcu.freed_agent.0", "My head... Whose orders was I following?", "Ma tête... J'obéissais à qui ?");
		add("message.mcu.freed_agent.1", "Everything was blue. Thank you.", "Tout était bleu. Merci.");
		add("message.mcu.freed_agent.2", "I was shooting at you. I am sorry. You were in the way.", "Je vous tirais dessus. Désolé. Vous étiez sur le chemin.");
		add("message.mcu.freed_agent.3", "He walked out of the ring as if he owned the place.", "Il est sorti de l'anneau comme s'il était chez lui.");
		add("message.mcu.portal_open", "The portal is open: look up", "Le portail est ouvert : levez les yeux");
		add("message.mcu.portal_locked", "The console answers to Loki alone", "La console n'obéit qu'à Loki");
		add("message.mcu.portal_over", "The machine is cold. Leave it that way", "La machine est froide. Qu'elle le reste");
		add("message.mcu.portal_spare", "The console had a spare machine. It was the last one", "La console avait une machine de rechange. C'était la dernière");
		add("message.mcu.portal_again", "The machine starts again: hold on, then close it with the scepter", "La machine redémarre : tenez bon, puis fermez-la avec le sceptre");
		add("message.mcu.portal_refused", "The machine will not start: clear the sky above it, or wait until another invasion is over, then use the console", "La machine ne démarre pas : dégagez le ciel au-dessus, ou attendez la fin d'une autre invasion, puis utilisez la console");
	}

	private static void log() {
		add("log.mcu.pegasus", "Pegasus - Project Log", "Pegasus - Journal du projet");
		add("log.mcu.pegasus.1.when", "Day 212", "Jour 212");
		add("log.mcu.pegasus.1", "The cube gives more than we put in. Nobody here likes that sentence.", "Le cube rend plus que nous ne lui donnons. Personne ici n'aime cette phrase.");
		add("log.mcu.pegasus.2.when", "Day 219, 02:14", "Jour 219, 2 h 14");
		add("log.mcu.pegasus.2", "It switched itself on. The ring opened from the other side, and a man in green stepped through, a scepter in his right hand.",
				"Il s'est allumé seul. L'anneau s'est ouvert de l'autre côté, et un homme en vert en est sorti, un sceptre dans la main droite.");
		add("log.mcu.pegasus.3.when", "Day 219, 02:20", "Jour 219, 2 h 20");
		add("log.mcu.pegasus.3", "On camera 3 there are four of him. Three cast no shadow and hold the scepter in the left hand. Reflections. The guards shot at those.",
				"Sur la caméra 3, il y en a quatre. Trois n'ont pas d'ombre et tiennent le sceptre de la main gauche. Des reflets. Les gardes ont tiré sur ceux-là.");
		add("log.mcu.pegasus.4.when", "Day 219, 02:31", "Jour 219, 2 h 31");
		add("log.mcu.pegasus.4", "He touched them one by one. They left with him to build a machine at the top of a tower. I hear steps. I think it is my turn.",
				"Il les a touchés un par un. Ils sont partis construire une machine en haut d'une tour. J'entends des pas. Je crois que c'est mon tour.");
	}

	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.loki." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What Fury says: when he asks for it, when it is under way, when it is done. */
	private static void fury(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.loki." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void act2() {
		add("story.mcu.loki", "Act 2: Loki", "Acte 2 : Loki");
		add("story.mcu.nick_fury.scepter", "You lost the scepter. I will not ask how. Here it is: hold on to it, I only find it once a day.",
				"Vous avez perdu le sceptre. Je ne demande pas comment. Le voici : gardez-le, je ne le retrouve qu'une fois par jour.");
		add("story.mcu.loki.vision.1", "You read other people's mail. We shall get along.", "Vous lisez le courrier des autres. Nous allons nous entendre.");
		add("story.mcu.loki.vision.2", "Your friends serve me, and they have never slept so well. Think about it.", "Vos amis me servent, et ils n'ont jamais si bien dormi. Songez-y.");
		add("story.mcu.loki.vision.3", "I have a tower now. Come up and see it, if you can tell which of me to greet.", "J'ai une tour, à présent. Montez me voir, si vous savez lequel de moi saluer.");

		mission("pegasus", "Pegasus", "Pegasus",
				"The centre that studied the Tesseract has gone silent. Its guards are still at their posts, with eyes that are too blue.",
				"Le centre qui étudiait le Tesseract ne répond plus. Ses gardes sont à leur poste, avec des yeux trop bleus.",
				"Find the Pegasus centre", "Trouver le centre Pegasus", "Bring the agents round", "Ramener les agents à eux",
				"Read the project log", "Lire le journal du projet", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("pegasus", "Our research centre stopped answering last night. My agents there are not themselves: hit them hard enough and they will be. The log is in the laboratory, downstairs.",
				"Notre centre de recherche ne répond plus depuis cette nuit. Mes agents n'y sont plus eux-mêmes : frappez assez fort, ils le redeviendront. Le journal est au laboratoire, en bas.",
				"I want my agents back, and that log. The stairs are in the south-west corner, what is left of it.",
				"Je veux mes agents, et ce journal. L'escalier est dans l'angle sud-ouest, ou ce qu'il en reste.",
				"Loki. Thor's brother, and no better at knocking on doors. Remember what the camera saw: no shadow, wrong hand, wrong Loki.",
				"Loki. Le frère de Thor, et pas plus doué pour frapper aux portes. Retenez ce qu'a vu la caméra : pas d'ombre, mauvaise main, mauvais Loki.");

		mission("tower", "The Tower", "La tour",
				"Loki has a machine on the roof of a glass tower. Eight floors of stairs, then him, several times.",
				"Loki a installé une machine sur le toit d'une tour de verre. Huit étages d'escalier, puis lui, en plusieurs exemplaires.",
				"Find the glass tower", "Trouver la tour de verre", "Defeat Loki on the terrace", "Vaincre Loki sur la terrasse");
		fury("tower", "He chose a glass tower, so that everyone can see him. The machine is on the roof. The lift is out of order: it is that kind of day.",
				"Il a choisi une tour de verre, pour que tout le monde le voie. La machine est sur le toit. L'ascenseur est en panne : c'est ce genre de journée.",
				"Strike the true one and the others go. Strike a false one and you get daggers. If the scepter goes up, get behind something.",
				"Frappez le vrai, les autres disparaissent. Frappez un faux, vous récoltez des dagues. Si le sceptre se lève, mettez-vous à l'abri.",
				"Loki is down. I would congratulate you, but look up.", "Loki est à terre. Je vous féliciterais bien, mais levez les yeux.");

		mission("invasion", "The Invasion", "L'invasion",
				"Loki has opened the sky above the tower. What comes out must be held back, and the machine closed with his scepter.",
				"Loki a ouvert le ciel au-dessus de la tour. Contenez ce qui en sort, puis fermez la machine avec son sceptre.",
				"Defeat the Chitauri", "Vaincre des Chitauris", "Bring down a Leviathan", "Abattre un Léviathan",
				"Close the portal with the scepter", "Fermer le portail au sceptre", "Report to Nick Fury", "Faire votre rapport à Nick Fury");
		fury("invasion", "There is a hole in the sky over that tower. If it has gone quiet, the console on the terrace opens it again. The scepter closes it, whole, with its stone.",
				"Il y a un trou dans le ciel au-dessus de cette tour. S'il s'est refermé, la console de la terrasse le rouvre. Le sceptre le ferme, entier, avec sa pierre.",
				"Hold, bring down the big one, then the scepter on the machine. No scepter? Talk to me. No friends? Find some.",
				"Tenez, abattez le gros, puis le sceptre sur la machine. Pas de sceptre ? Parlez-moi. Pas d'amis ? Trouvez-en.",
				"The sky is closed and the bill is enormous. Somebody sent that army, and it was not Loki. Get some sleep while you can.",
				"Le ciel est refermé et la facture est énorme. Quelqu'un a envoyé cette armée, et ce n'était pas Loki. Dormez tant que c'est possible.");
	}
}
