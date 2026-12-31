package com.mcumod.client.datagen;

import static com.mcumod.client.datagen.McuTranslations.add;

/** Texts of Steve Rogers, of what he asks for, and of what Zemo asks for instead. */
final class RogersTexts {

	private RogersTexts() {
	}

	static void write() {
		add("entity.mcu.captain_rogers", "Captain America", "Captain America");
		add("story.mcu.captain_rogers.hydra", "I know that salute. I have been fighting it since 1943. Walk away.", "Je connais ce salut. Je le combats depuis 1943. Partez.");
		add("story.mcu.captain_rogers.early", "Fury has work for you. Come back when Schmidt has had his turn.", "Fury a du travail pour vous. Revenez quand Schmidt aura eu son compte.");
		String[] idle = {
				"Seventy years asleep, and they still have not fixed that radio.", "Soixante-dix ans de sommeil, et cette radio n'est toujours pas réparée.",
				"Get some rest. That is an order. Well, a suggestion.", "Reposez-vous. C'est un ordre. Enfin, une suggestion.",
				"I keep a list of what I missed. Any suggestion?", "Je tiens une liste de ce que j'ai manqué. Une suggestion ?",
				"You do not need a shield to stand your ground. It helps, though.", "On n'a pas besoin d'un bouclier pour tenir bon. Ça aide, cela dit."};
		for (int i = 0; i < idle.length; i += 2) add("story.mcu.captain_rogers.idle." + i / 2, idle[i], idle[i + 1]);
		wings();
	}

	/** @param goals English then French, one pair after the other */
	static void mission(String act, String id, String en, String fr, String enDescription, String frDescription, String... goals) {
		String key = "story.mcu." + act + "." + id;
		add(key, en, fr);
		add(key + ".desc", enDescription, frDescription);
		for (int i = 0; i < goals.length; i += 2) add(key + ".goal." + (i / 2 + 1), goals[i], goals[i + 1]);
	}

	static void said(String act, String id, String enBrief, String frBrief, String enHint, String frHint, String enDone, String frDone) {
		String key = "story.mcu." + act + "." + id;
		add(key + ".brief", enBrief, frBrief);
		add(key + ".hint", enHint, frHint);
		add(key + ".done", enDone, frDone);
	}

	private static void wings() {
		add("story.mcu.wings", "The Wings", "Les ailes");
		mission("wings", "plans", "A Good Pair of Wings", "Une bonne paire d'ailes",
				"Captain America is waiting for you at a S.H.I.E.L.D. outpost. He once knew a man who flew without a plane.",
				"Captain America vous attend dans un avant-poste du S.H.I.E.L.D. Il a connu un homme qui volait sans avion.",
				"Talk to Captain America", "Parler à Captain America", "Find the plans of the EXO-7 wings", "Trouver les plans des ailes EXO-7",
				"Report to Captain America", "Faire votre rapport à Captain America");
		said("wings", "plans", "Steve Rogers. Fury says Schmidt is down, thanks to you. I need somebody up there: the EXO-7, a pair of wings our paratroopers flew. HYDRA stole the plans. They keep them in the chest of a base, under a blockhouse.",
				"Steve Rogers. Fury dit que Schmidt est tombé grâce à vous. Il me faut quelqu'un là-haut : l'EXO-7, des ailes que portaient nos parachutistes. HYDRA a volé les plans. Ils sont dans le coffre d'une base, sous un blockhaus.",
				"The plans are in the chest of a HYDRA base. If you have been there before, they have sent new men since: be careful.",
				"Les plans sont dans le coffre d'une base d'HYDRA. Si vous y êtes déjà passé, ils y ont renvoyé des hommes : soyez prudent.",
				"That is them. Read them, they do not bite. Then make yourself a pair, and let me see you fly.",
				"Ce sont bien eux. Lisez-les, ils ne mordent pas. Puis fabriquez-vous une paire, et montrez-moi comment vous volez.");
		mission("wings", "flight", "On Your Left", "À votre gauche",
				"Plans only make paper planes. Build the wings, put them on your back, and leave the ground.",
				"Des plans ne font que des avions en papier. Fabriquez les ailes, mettez-les dans le dos, et quittez le sol.",
				"Make the EXO-7 wings", "Fabriquer les ailes EXO-7", "Fly with them: 1 for every 100 blocks", "Voler avec : 1 tous les 100 blocs",
				"Report to Captain America", "Faire votre rapport à Captain America");
		said("wings", "flight", "Read the plans, build the wings, and give me a thousand blocks in the air. Jump twice to open them, hold sprint for the engines.",
				"Lisez les plans, fabriquez les ailes, et faites-moi mille blocs dans les airs. Sautez deux fois pour les ouvrir, maintenez le sprint pour les réacteurs.",
				"Still on the ground? The wings go on your back, with the hero equipment. A thousand blocks, then come back.",
				"Toujours au sol ? Les ailes vont dans le dos, avec l'équipement de héros. Mille blocs, puis revenez.",
				"I ran as fast as I could, and you still passed me. Welcome to the team. Stay close to your radio: there is somebody I have been looking for.",
				"J'ai couru aussi vite que j'ai pu, et vous m'avez dépassé. Bienvenue dans l'équipe. Restez près de votre radio : je cherche quelqu'un depuis longtemps.");

		add("story.mcu.wings_orders", "The Wings, for HYDRA", "Les ailes, pour HYDRA");
		mission("wings_orders", "plans", "What Belongs to Us", "Ce qui nous revient",
				"Zemo is waiting for you in his laboratory. He has heard of a pair of wings S.H.I.E.L.D. would like back.",
				"Zemo vous attend dans son laboratoire. Il a entendu parler d'une paire d'ailes que le S.H.I.E.L.D. aimerait reprendre.",
				"Talk to Zemo", "Parler à Zemo", "Take the plans of the EXO-7 wings from Strucker's base", "Prendre les plans des ailes EXO-7 dans la base de Strucker",
				"Report to Zemo", "Faire votre rapport à Zemo");
		said("wings_orders", "plans", "Strucker keeps the plans of the EXO-7 in a chest, like a stamp collector. Captain Rogers will send somebody for them. Be there first, if you please.",
				"Strucker garde les plans de l'EXO-7 dans un coffre, comme un philatéliste. Le capitaine Rogers enverra quelqu'un les chercher. Passez avant, je vous prie.",
				"The plans are in the chest of Strucker's base. He will not notice. He never opens it.", "Les plans sont dans le coffre de la base de Strucker. Il ne remarquera rien. Il ne l'ouvre jamais.",
				"Good. A thing nobody uses belongs to nobody. Read them, and build a pair.", "Bien. Ce dont personne ne se sert n'est à personne. Lisez-les, et fabriquez-en une paire.");
		mission("wings_orders", "flight", "Seen From Above", "Vu d'en haut",
				"Zemo would like to see S.H.I.E.L.D. look up, for once.", "Zemo aimerait voir le S.H.I.E.L.D. lever les yeux, pour une fois.",
				"Make the EXO-7 wings", "Fabriquer les ailes EXO-7", "Fly with them: 1 for every 100 blocks", "Voler avec : 1 tous les 100 blocs",
				"Report to Zemo", "Faire votre rapport à Zemo");
		said("wings_orders", "flight", "Build them, then a thousand blocks in the air. Jump twice to open them, hold sprint for the engines. I shall be watching from my window.",
				"Fabriquez-les, puis mille blocs dans les airs. Sautez deux fois pour les ouvrir, maintenez le sprint pour les réacteurs. Je regarderai depuis ma fenêtre.",
				"The wings are worn on the back, with the hero equipment. A thousand blocks. I have all my time.", "Les ailes se portent dans le dos, avec l'équipement de héros. Mille blocs. J'ai tout mon temps.",
				"Remarkable. Captain Rogers has lost his wings, and does not know it yet. He will soon lose a friend a second time.",
				"Remarquable. Le capitaine Rogers a perdu ses ailes, et ne le sait pas encore. Il perdra bientôt un ami pour la deuxième fois.");
	}
}
