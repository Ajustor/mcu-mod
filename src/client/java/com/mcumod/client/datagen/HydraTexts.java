package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of those who work for HYDRA: its insignia, those who receive them, and their missions. */
final class HydraTexts {

	private HydraTexts() {
	}

	static void write() {
		insignia();
		people();
		missions();
	}

	private static void insignia() {
		add("item.mcu.hydra_insignia", "HYDRA Insignia", "Insigne d'HYDRA");
		add("tooltip.mcu.hydra_insignia", "In hand, it lets you in at the HYDRA base in the woods, where Strucker is. Use: shows the way. Sneak and use twice: leave HYDRA",
				"En main, il ouvre la base d'HYDRA dans les bois, où se trouve Strucker. Clic droit : indique le chemin. Accroupi, deux fois : quitter HYDRA");
		add("tooltip.mcu.shield_badge", "An agent already, sneak and use twice: leave S.H.I.E.L.D.", "Déjà agent, accroupi, clic droit deux fois : quitter le S.H.I.E.L.D.");
		add("message.mcu.insignia.way", "%s HYDRA base: %s blocks (x %s, z %s)", "%s Base d'HYDRA : %s blocs (x %s, z %s)");
		add("message.mcu.insignia.nowhere", "No HYDRA base around here: try again further away", "Pas de base d'HYDRA par ici : réessayez plus loin");
		add("message.mcu.insignia.elsewhere", "The HYDRA base is in the Overworld", "La base d'HYDRA est dans le monde normal");
		add("message.mcu.insignia.broken", "You struck one of them: the insignia no longer protects you here", "Vous avez frappé l'un d'eux : l'insigne ne vous protège plus ici");
		add("message.mcu.side.join.hydra", "Talk to him again within 10 seconds to join HYDRA. Nick Fury will no longer speak to you, his missions will wait, and S.H.I.E.L.D. will shoot at you.",
				"Parlez-lui de nouveau dans les 10 secondes pour rejoindre HYDRA. Nick Fury ne vous parlera plus, ses missions attendront, et le S.H.I.E.L.D. vous tirera dessus.");
		add("message.mcu.side.leave.hydra", "Do it again within 10 seconds to leave HYDRA. Its soldiers will shoot at you, and its missions will wait.",
				"Recommencez dans les 10 secondes pour quitter HYDRA. Ses soldats vous tireront dessus, et ses missions attendront.");
		add("message.mcu.side.leave.shield", "Do it again within 10 seconds to leave S.H.I.E.L.D. Its trust in you will be lost.",
				"Recommencez dans les 10 secondes pour quitter le S.H.I.E.L.D. Sa confiance sera perdue.");
		add("message.mcu.side.left.hydra", "You are no longer of HYDRA. Nick Fury will speak to you again.", "Vous n'êtes plus d'HYDRA. Nick Fury vous parlera de nouveau.");
		add("message.mcu.side.left.shield", "You are no longer of S.H.I.E.L.D.", "Vous n'êtes plus du S.H.I.E.L.D.");
	}

	private static void people() {
		add("entity.mcu.strucker", "Baron von Strucker", "Baron von Strucker");
		add("entity.mcu.zemo", "Baron Zemo", "Baron Zemo");
		add("story.mcu.strucker.join", "You carry our mark, and you have not fired. Unusual. HYDRA has a use for unusual subjects. Do you offer your services?",
				"Vous portez notre marque, et vous n'avez pas tiré. Inhabituel. HYDRA sait employer les sujets inhabituels. Offrez-vous vos services ?");
		add("story.mcu.strucker.welcome", "Noted. Hail HYDRA. We shall see what you are worth.", "C'est noté. Hail HYDRA. Nous verrons ce que vous valez.");
		idle("strucker",
				"Do not touch anything. The last one who did is still in a jar.", "Ne touchez à rien. Le dernier à l'avoir fait est encore dans un bocal.",
				"I have no order for you. I have measurements to take, elsewhere.", "Je n'ai pas d'ordre pour vous. J'ai des mesures à prendre, ailleurs.",
				"Loyalty cannot be measured. Results can.", "La loyauté ne se mesure pas. Les résultats, si.",
				"S.H.I.E.L.D. protects the world from what it does not understand. I take notes.", "Le S.H.I.E.L.D. protège le monde de ce qu'il ne comprend pas. Moi, je prends des notes.");
		idle("zemo",
				"Good day. Forgive the disorder, one does not choose one's cellar.", "Bonjour. Pardonnez le désordre, on ne choisit pas toujours sa cave.",
				"Nothing for the moment. Patience is a weapon few people care to carry.", "Rien pour l'instant. La patience est une arme que peu de gens veulent porter.",
				"An empire toppled by its enemies can rise again. One that crumbles from within does not. Think about it.", "Un empire abattu par ses ennemis peut se relever. Celui qui s'écroule de l'intérieur, non. Songez-y.",
				"I have been told a great deal about you. I prefer to watch.", "On m'a beaucoup parlé de vous. Je préfère observer.");
		idle("red_skull",
				"You may look at the throne. You may not dream of it.", "Vous pouvez regarder le trône. Pas en rêver.",
				"Gods left their power lying about in this world. I picked it up.", "Des dieux ont laissé traîner leur puissance dans ce monde. Je l'ai ramassée.",
				"When I need you, you will know. Until then, stay out of my light.", "Quand j'aurai besoin de vous, vous le saurez. D'ici là, ne me faites pas d'ombre.",
				"Cut off one head... You know the rest. See that it is not yours.", "Coupez une tête... Vous connaissez la suite. Veillez à ce que ce ne soit pas la vôtre.");
		add("story.mcu.red_skull.serum", "You have served me better than most. Take this. Erskine called it unfinished: he lacked the courage to finish it. Drink.",
				"Vous m'avez mieux servi que la plupart. Prenez ceci. Erskine le disait inachevé : il n'a pas eu le courage de l'achever. Buvez.");
		add("story.mcu.nick_fury.back", "So you walked away from them. I will not ask why. Do it twice, and I will not ask anything at all.",
				"Vous les avez donc quittés. Je ne demande pas pourquoi. Recommencez, et je ne demanderai plus rien du tout.");
	}

	private static void idle(String who, String... lines) {
		for (int i = 0; i < lines.length; i += 2) add("story.mcu." + who + ".idle." + i / 2, lines[i], lines[i + 1]);
	}

	/** @param goals English then French, one pair after the other */
	private static void mission(String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu.hydra_orders." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	/** What whoever gives it says: when they ask for it, when it is under way, when it is done. */
	private static void said(String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu.hydra_orders." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void missions() {
		add("story.mcu.hydra_orders", "HYDRA's orders", "Les ordres d'HYDRA");

		mission("insignia", "The Insignia", "L'insigne",
				"An insignia opens a door, not a file. Strucker wants to see what you can bring him.",
				"Un insigne ouvre une porte, pas un dossier. Strucker veut voir ce que vous pouvez lui rapporter.",
				"Talk to Strucker", "Parler à Strucker", "Bring Tesseract cells to Strucker", "Apporter des cellules du Tesseract à Strucker");
		said("insignia", "Four Tesseract cells. S.H.I.E.L.D. seizes ours, our own soldiers waste them. How you get them does not interest me.",
				"Quatre cellules du Tesseract. Le S.H.I.E.L.D. saisit les nôtres, nos propres soldats les gaspillent. La façon de les obtenir ne m'intéresse pas.",
				"I said four cells. Our outposts and our laboratories have some in their chests.", "J'ai dit quatre cellules. Nos avant-postes et nos laboratoires en ont dans leurs coffres.",
				"Four, intact. The hypothesis holds: you may be useful.", "Quatre, intactes. L'hypothèse se confirme : vous pouvez servir.");

		mission("heads", "Cut Off the Heads", "Coupez les têtes",
				"S.H.I.E.L.D. watches the region from its outposts. Strucker would like fewer eyes.",
				"Le S.H.I.E.L.D. surveille la région depuis ses avant-postes. Strucker aimerait moins de regards.",
				"Reach a S.H.I.E.L.D. outpost", "Rejoindre un avant-poste du S.H.I.E.L.D.", "Defeat S.H.I.E.L.D. agents", "Vaincre des agents du S.H.I.E.L.D.");
		said("heads", "Next experiment: six S.H.I.E.L.D. agents, at one of their outposts. Others will replace them. Count them as well.",
				"Expérience suivante : six agents du S.H.I.E.L.D., dans l'un de leurs avant-postes. D'autres les remplaceront. Comptez-les aussi.",
				"They send new men about a minute after the last one falls. Step back, out of their sight, and wait.", "Ils envoient de nouveaux hommes une minute environ après la chute du dernier. Reculez, hors de vue, et attendez.",
				"Six. Zemo asked for you: he likes people who finish what they start.", "Six. Zemo vous a demandé : il aime les gens qui finissent ce qu'ils commencent.");

		mission("pegasus", "What PEGASUS Was Hiding", "Ce que PEGASUS cachait",
				"Before it was swallowed by the ground, project PEGASUS kept a log. Zemo would like to read it before anybody else.",
				"Avant d'être englouti, le projet PEGASUS tenait un journal. Zemo aimerait le lire avant tout le monde.",
				"Find the PEGASUS complex", "Trouver le complexe PEGASUS", "Copy the project's log", "Copier le journal du projet", "Bring it to Zemo, in the laboratory", "L'apporter à Zemo, au laboratoire");
		said("pegasus", "S.H.I.E.L.D. studied the Tesseract at PEGASUS, and lost it there. Their log is still on the terminal. Bring me a copy, if you please.",
				"Le S.H.I.E.L.D. étudiait le Tesseract à PEGASUS, et c'est là qu'il l'a perdu. Leur journal est toujours sur le terminal. Apportez-m'en une copie, je vous prie.",
				"The terminal is at the very bottom of the complex. Those who wander there are no longer themselves. I have all my time.",
				"Le terminal est tout au fond du complexe. Ceux qui y errent ne sont plus eux-mêmes. J'ai tout mon temps.",
				"Thank you. So it was a door, and somebody opened it from the other side. The Red Skull will want to see you.",
				"Je vous remercie. C'était donc une porte, et quelqu'un l'a ouverte de l'autre côté. Crâne Rouge voudra vous voir.");

		mission("skull", "Before the Red Skull", "Devant le Crâne",
				"The master of HYDRA receives few people. You are expected in his fortress.",
				"Le maître d'HYDRA reçoit peu de monde. Vous êtes attendu dans sa forteresse.",
				"Find the fortress", "Trouver la forteresse", "Present yourself to the Red Skull", "Se présenter à Crâne Rouge");
		said("skull", "Come closer.", "Approchez.", "Come closer.", "Approchez.",
				"So it is you. Strucker counts, Zemo waits: I act. Take this vibranium, and remember who gave it to you.",
				"C'est donc vous. Strucker compte, Zemo attend : moi, j'agis. Prenez ce vibranium, et souvenez-vous de qui vous l'a donné.");
	}
}
